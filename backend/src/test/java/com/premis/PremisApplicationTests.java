package com.premis;

/*
 1216_김암_임의 포트에서 Spring Boot 웹 서버가 정상적으로 시작되는지 검증하는 테스트 구현
 */

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PremisApplicationTests {

    // 임의 포트로 웹 서버를 시작하면 양수인 포트 번호가 할당된다.
    @Test
    void startsWebServer(@LocalServerPort int port) {
        assertTrue(port > 0);
    }
}
