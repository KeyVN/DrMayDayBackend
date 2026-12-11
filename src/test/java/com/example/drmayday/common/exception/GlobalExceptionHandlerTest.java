package com.example.drmayday.common.exception;

import com.example.drmayday.features.security.SecurityConfig;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new EchoController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @RestController
    static class EchoController {
        @PostMapping("/echo")
        String echo(@RequestBody Body body) {
            return "ok";
        }

        @GetMapping("/forbidden")
        String forbidden() {
            throw new AccessDeniedException("Access Denied");
        }

        @PostMapping("/validated")
        String validated(@Valid @RequestBody ValidatedBody body) {
            return "ok";
        }

        @GetMapping("/dup-his")
        String dupHis() {
            throw new DataIntegrityViolationException(
                    "duplicate",
                    new ConstraintViolationException("dup", new SQLException("duplicate key"), "uq_benh_nhan_ma_his")
            );
        }

        @GetMapping("/dup-email")
        String dupEmail() {
            throw new DataIntegrityViolationException(
                    "duplicate",
                    new ConstraintViolationException("dup", new SQLException("duplicate key"), "uq_nguoi_email_lower")
            );
        }

        @GetMapping("/dup-generic")
        String dupGeneric() {
            throw new DataIntegrityViolationException("duplicate key value violates unique constraint \"uq_other_idx\"");
        }
    }

    static class ValidatedBody {
        @NotBlank(message = "Thiếu tham số bắt buộc: exam_id")
        public String examId;

        @Size(max = 5, message = "Tên quá dài")
        public String code;
    }

    static class Body {
        @JsonProperty("chi_so")
        public BigDecimal chiSo;
        @JsonProperty("items")
        public List<Item> items;
    }

    static class Item {
        @JsonProperty("so_luong")
        public Integer soLuong;
    }

    @Nested
    @DisplayName("handleHttpMessageNotReadableException")
    class UnreadableBody {

        @Test
        @DisplayName("[Unhappy Path] Field sai kiểu trả về 2002 kèm tên field")
        void topLevelFieldWrongType() throws Exception {
            mockMvc.perform(post("/echo").contentType(MediaType.APPLICATION_JSON).content("{\"chi_so\": \"cao\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"))
                    .andExpect(jsonPath("$.message").value("Giá trị của trường chi_so không đúng kiểu dữ liệu"));
        }

        @Test
        @DisplayName("[Unhappy Path] Field lồng trong danh sách sai kiểu trả về đường dẫn đầy đủ")
        void nestedFieldWrongType() throws Exception {
            mockMvc.perform(post("/echo").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\": [{\"so_luong\": 1}, {\"so_luong\": \"hai\"}]}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"))
                    .andExpect(jsonPath("$.message").value("Giá trị của trường items[1].so_luong không đúng kiểu dữ liệu"));
        }

        @Test
        @DisplayName("[Unhappy Path] JSON sai cú pháp trả về 2003 và báo JSON không hợp lệ")
        void malformedJson() throws Exception {
            mockMvc.perform(post("/echo").contentType(MediaType.APPLICATION_JSON).content("{\"chi_so\": "))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("Nội dung request body không phải JSON hợp lệ"));
        }

        @Test
        @DisplayName("[Unhappy Path] Thiếu request body trả về 2003 và báo thiếu body")
        void missingBody() throws Exception {
            mockMvc.perform(post("/echo").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("Thiếu hoặc không đọc được nội dung request body"));
        }
    }

    @Nested
    @DisplayName("handleAccessDeniedException")
    class AccessDeniedHandling {

        @Test
        @DisplayName("[Unhappy Path] GlobalExceptionHandler trả HTTP 403 và code 1009 cho AccessDeniedException")
        void accessDenied_returnsSlideForbidden1009() throws Exception {
            mockMvc.perform(get("/forbidden"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("[Unhappy Path] SecurityConfig customAccessDeniedHandler trả HTTP 403 và code 1009")
        void securityConfigAccessDeniedHandler_returnsSlideForbidden1009() throws Exception {
            SecurityConfig config = new SecurityConfig(null, new ObjectMapper());
            AccessDeniedHandler handler = ReflectionTestUtils.invokeMethod(config, "customAccessDeniedHandler");
            assertThat(handler).isNotNull();

            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpServletResponse response = new MockHttpServletResponse();
            handler.handle(request, response, new AccessDeniedException("Forbidden"));

            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(response.getContentAsString()).contains("\"code\":\"1009\"");
        }
    }

    @Nested
    @DisplayName("Wave2ErrorMappings")
    class Wave2ErrorMappings {

        @Test
        @DisplayName("[Unhappy Path] DataIntegrityViolationException maps unique constraints without falsely returning USER_PHONE_ALREADY_EXISTS")
        void dataIntegrityViolation_mapsSpecificUniqueConstraintsAndConflictFallback() throws Exception {
            mockMvc.perform(get("/dup-his"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("3015"));

            mockMvc.perform(get("/dup-email"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"))
                    .andExpect(jsonPath("$.message").value("Email đã được sử dụng"));

            mockMvc.perform(get("/dup-generic"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }

        @Test
        @DisplayName("[Unhappy Path] Validation preserves custom Vietnamese messages and handles 405 and 415 cleanly")
        void validationAndHttpProtocolErrors_returnStructuredResponses() throws Exception {
            mockMvc.perform(post("/validated")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":\"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"))
                    .andExpect(jsonPath("$.message").value("Thiếu tham số bắt buộc: exam_id"));

            mockMvc.perform(post("/validated")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"examId\":\"1\",\"code\":\"123456\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"))
                    .andExpect(jsonPath("$.message").value("Tên quá dài"));

            mockMvc.perform(get("/echo"))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.code").value("405"));

            mockMvc.perform(post("/echo")
                            .contentType(MediaType.TEXT_PLAIN)
                            .content("plain"))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.code").value("415"));
        }
    }
}
