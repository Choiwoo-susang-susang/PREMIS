-- 기존 지급액은 보존한다. 두 컬럼이 공존하면 어느 값이 맞는지 먼저 확인한다.
DO $migration$
DECLARE
    has_old boolean;
    has_new boolean;
BEGIN
    SELECT count(*) FILTER (WHERE column_name = 'landlord_payment') > 0,
           count(*) FILTER (WHERE column_name = 'lease_payment') > 0
      INTO has_old, has_new
      FROM information_schema.columns
     WHERE table_schema = 'app' AND table_name = 'building_month_kpi';

    IF has_old AND has_new THEN
        RAISE EXCEPTION 'Both payment columns exist. Reconcile them before migration.';
    ELSIF has_new THEN
        RETURN;
    ELSIF has_old THEN
        ALTER TABLE app.building_month_kpi RENAME COLUMN landlord_payment TO lease_payment;
        -- 기존 NULL(미등록)과 실제 0원(면제)을 구분한 뒤 금액을 정규화한다.
        IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                        WHERE table_schema = 'app' AND table_name = 'building_month_kpi'
                          AND column_name = 'master_lease_registered') THEN
            ALTER TABLE app.building_month_kpi
                ADD COLUMN master_lease_registered boolean NOT NULL DEFAULT false;
            UPDATE app.building_month_kpi SET master_lease_registered = true
             WHERE lease_payment IS NOT NULL;
        END IF;

        IF EXISTS (SELECT 1 FROM app.building_month_kpi
                    WHERE lease_payment IS DISTINCT FROM trunc(lease_payment)
                       OR (master_lease_registered AND lease_payment IS NULL)) THEN
            RAISE EXCEPTION 'Check fractional payments or missing registered payments before migration.';
        END IF;
        UPDATE app.building_month_kpi SET lease_payment = 0 WHERE lease_payment IS NULL;
        ALTER TABLE app.building_month_kpi
            ALTER COLUMN lease_payment TYPE numeric(15, 0),
            ALTER COLUMN lease_payment SET DEFAULT 0,
            ALTER COLUMN lease_payment SET NOT NULL;
    ELSE
        ALTER TABLE app.building_month_kpi
            ADD COLUMN lease_payment numeric(15, 0) NOT NULL DEFAULT 0;
    END IF;
END;
$migration$;
