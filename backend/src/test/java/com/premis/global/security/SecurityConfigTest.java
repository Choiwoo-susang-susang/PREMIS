package com.premis.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.premis.domain.user.controller.UserController;
import com.premis.domain.user.repository.UserAccountRepository;
import com.premis.domain.user.service.UserService;
import com.premis.global.config.CorsConfig;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class, CorsConfig.class,
        UserService.class, SecurityConfigTest.TestEndpoints.class})
class SecurityConfigTest extends SecurityMvcSupport {

    // /api/me의 계정 동기화는 실제 UserService를 사용하고 저장소만 대체한다.
    @MockitoBean
    private UserAccountRepository userAccountRepository;

    // D-08 v1.3 기준. API-09 이관용 파일은 관리자도 업로드할 수 있다.
    @ParameterizedTest(name = "{0} {1} {2} {3}")
    @CsvFileSource(resources = "/fixtures/api-permissions.csv", numLinesToSkip = 1)
    void enforcesApiPermissions(String id, String method, String url, String type, String allowed) throws Exception {
        List<String> allowedRoles = List.of(allowed.split(" "));
        for (Role role : Role.values()) {
            givenRoles("default-roles-premis", role.name());
            var call = type == null ? request(HttpMethod.valueOf(method), url)
                    : multipart(url).file("file", new byte[]{1}).param("type", type);
            var result = mvc.perform(call.header("Authorization", "Bearer sample"));
            int actual = result.andReturn().getResponse().getStatus();
            if (allowedRoles.contains(role.name())) {
                assertThat(actual).as("%s %s", id, role).isBetween(200, 299);
                if (url.equals("/api/me")) {
                    result.andExpect(jsonPath("$.data.role").value(role.name()));
                }
                if (id.equals("API-09")) {
                    result.andExpect(status().isCreated())
                            .andExpect(jsonPath("$.type").value(type));
                }
            } else {
                assertThat(actual).as("%s %s", id, role).isEqualTo(403);
                result.andExpect(jsonPath("$.success").value(false));
            }
        }
    }

    @Test
    void usesEmployeeNumberAsPrincipalName() throws Exception {
        givenRoles("PM");
        mvc.perform(get("/api/buildings").header("Authorization", "Bearer sample"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.principal").value("170001"));
    }

    @Test
    void rejectsBuildingRegistrationWithoutPremisRole() throws Exception {
        givenRoles("default-roles-premis");
        mvc.perform(post("/api/buildings").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void rejectsBuildingRegistrationWithoutToken() throws Exception {
        mvc.perform(post("/api/buildings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void keepsGrantedRolesWhenTokenContainsMultipleRoles() throws Exception {
        givenRoles("PM", "ADMIN");
        mvc.perform(get("/api/me").header("Authorization", "Bearer sample"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
        mvc.perform(post("/api/buildings").header("Authorization", "Bearer sample"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer sample"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/monthly-reports").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @Test
    void migrationUploadStillRequiresPremisRole() throws Exception {
        mvc.perform(multipart("/api/uploads").file("file", new byte[]{1})
                        .param("type", "LEGACY_CONTRACT"))
                .andExpect(status().isUnauthorized());
        givenRoles("default-roles-premis");
        mvc.perform(multipart("/api/uploads").file("file", new byte[]{1})
                        .param("type", "LEGACY_CONTRACT").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsUnlistedMethodEvenForAdmin() throws Exception {
        givenRoles("ADMIN");
        mvc.perform(post("/api/admin/users").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PM", "EXECUTIVE", "ACCOUNTANT", "ADMIN"})
    void rejectsUnlistedRoutesAndMethods(String role) throws Exception {
        givenRoles(role);
        mvc.perform(get("/api/unlisted").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/buildings/42").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PM", "EXECUTIVE", "ACCOUNTANT", "ADMIN"})
    void emptyUploadTypeIsNotAnOmittedHistoryFilter(String role) throws Exception {
        givenRoles(role);
        mvc.perform(get("/api/uploads").param("type", "").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/uploads").param("type", "").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PM", "EXECUTIVE", "ACCOUNTANT", "ADMIN"})
    void rejectsMissingUnknownOrAmbiguousUploadType(String role) throws Exception {
        givenRoles(role);
        mvc.perform(multipart("/api/uploads").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/uploads").param("type", "UNKNOWN").header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/uploads").param("type", "DEPOSIT", "LEGACY_CONTRACT")
                        .header("Authorization", "Bearer sample"))
                .andExpect(status().isForbidden());
    }

    // 미구현 업무 API의 권한만 확인한다. 실제 사용자나 건물을 생성하지 않는다.
    @RestController
    static class TestEndpoints {
        // 미구현 경로도 보안 필터를 통과했다면 성공하도록 한다. 실제 /api/me가 우선한다.
        @RequestMapping("/api/**")
        void allowed() {
        }

        @GetMapping({"/api/admin/users", "/api/buildings"})
        Map<String, String> list(Principal principal) {
            return Map.of("principal", principal.getName());
        }

        @PostMapping("/api/buildings")
        @ResponseStatus(HttpStatus.CREATED)
        void createBuilding() {
        }

        // 실제 업로드 구현과 분리해서 파일과 type이 보안 필터를 통과했는지만 확인한다.
        @PostMapping("/api/uploads")
        @ResponseStatus(HttpStatus.CREATED)
        Map<String, String> upload(@RequestParam("file") MultipartFile file, @RequestParam("type") String type) {
            return Map.of("type", type);
        }
    }
}
