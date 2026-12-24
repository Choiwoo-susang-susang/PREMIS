/*
 * 1217_백종민_Keycloak 연결 설정과 로그인 확인
 * 1221_이관용_typescript로 변경
 * 1221_백종민_Keycloak 주소를 상수로 내보내기
 */

import Keycloak from 'keycloak-js';

export const KEYCLOAK_URL = import.meta.env.VITE_KEYCLOAK_URL ?? 'http://localhost:8180'

const keycloak = new Keycloak({
    url: KEYCLOAK_URL,
    realm: 'premis',
    clientId: 'premis-web',
})

let initPromise: Promise<boolean> | null = null;

// 로그인 확인은 앱 전체에서 한번만 한다(개발 모드에서 화면이 두번 그려져도 한번)
export function initKeycloak() {
    if(!initPromise) {
        initPromise = keycloak.init({
            onLoad: 'login-required',     // 로그인 전이면 Keycloak 로그인 화면으로 보낸다
            pkceMethod: 'S256',           // PKCE를 사용한다
            checkLoginIframe: false,      // 로그인 상태 확인 iframe을 사용하지 않는다
        })
    }
    return initPromise;
}

export default keycloak;