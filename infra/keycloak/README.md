
# 로컬 Keycloak 실행

`realm-premis.json`에 로컬 개발용 realm `premis`가 들어 있다.
역할(EXECUTIVE·PM·ACCOUNTANT·ADMIN), 클라이언트(premis-web, premis-dev-cli), 토큰 aud(premis-api), 5회 실패 잠금, 비밀번호 8자 이상, 로그인·관리 이벤트 기록(30일), 재발급 토큰 1회용, 테스트 계정 16개.
운영 환경에서는 쓰지 않는다. premis-dev-cli와 테스트 계정은 로컬 전용이다.

## 처음 실행

Docker Desktop을 켜고, 저장소 루트(PREMIS 폴더)에서 PowerShell로 실행한다.

```powershell
docker run -d --name premis-keycloak -p 8180:8080 -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin -v "${PWD}\infra\keycloak:/opt/keycloak/data/import" quay.io/keycloak/keycloak:26.4 start-dev --import-realm
```

- 30초쯤 뒤 http://localhost:8180/realms/premis 가 열리면 준비 완료
- 관리 콘솔: http://localhost:8180 (admin / admin, 로컬 전용)

## 다음부터

PC를 다시 켜면 컨테이너가 꺼져 있다.

```powershell
docker start premis-keycloak
```

## 테스트 계정

사번 규칙: 입사년도 뒤 2자리 + 그해 입사 순번 4자리 (예: 170001). 이메일은 사번@premis.example. 순번 9001 이후는 테스트 전용.

| 사번 | 이름 | 역할 | 비고 |
|---|---|---|---|
| 120001 | 한도윤 | EXECUTIVE | 더미 |
| 150001 | 서지안 | EXECUTIVE | 더미 |
| 170001 | 임시우 | PM | 더미 |
| 180001 | 윤서아 | ACCOUNTANT | 더미 |
| 190001 | 오하린 | PM | 더미 |
| 200001 | 문태오 | ADMIN | 더미 |
| 210001 | 장하준 | ACCOUNTANT | 더미 |
| 210002 | 신유찬 | PM | 더미 |
| 230001 | 배수민 | ADMIN | 더미 |
| 240001 | 권나은 | PM | 더미 |
| 260001 | 김암 | EXECUTIVE | 팀원 |
| 260002 | 김주형 | PM | 팀원 |
| 260003 | 이관용 | ACCOUNTANT | 팀원 |
| 260004 | 백종민 | ADMIN | 팀원 |
| 269001 | 테스트무역할 | 없음 | 역할 없는 계정 (403 확인용) |
| 269002 | 테스트잠금 | PM | 5회 실패 잠금 확인용 |

계정 id(토큰의 sub)는 공용 DB `app.user_account.keycloak_sub`와 같다. 로그인하면 그 사람의 행과 연결된다.
비밀번호는 모두 같고, 팀 단톡에 공지한 값을 쓴다.

## 백엔드와 같이 쓰기

`backend/src/main/resources/application.yml`의 기본 발급처가 `http://localhost:8180/realms/premis`다. 포트를 바꾸면 백엔드 실행 설정에 환경 변수 `KEYCLOAK_ISSUER`도 같이 바꾼다.

## realm 설정을 바꿨다면

콘솔에서 바꾼 설정은 내 컨테이너에만 남는다. 팀과 맞추려면 `realm-premis.json`을 다시 내보내 PR로 올린다.
이미 만든 컨테이너는 파일이 바뀌어도 다시 읽지 않는다. 새 파일을 반영하려면 `docker rm -f premis-keycloak`으로 지우고 처음 실행부터 다시 한다.