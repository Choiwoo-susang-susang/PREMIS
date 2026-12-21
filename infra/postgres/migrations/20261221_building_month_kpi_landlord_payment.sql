-- 기존 월의 미확정 지급액은 NULL로 유지하고 면제가 확인된 경우에만 0을 기록한다.
ALTER TABLE app.building_month_kpi
    ADD COLUMN IF NOT EXISTS landlord_payment numeric;
