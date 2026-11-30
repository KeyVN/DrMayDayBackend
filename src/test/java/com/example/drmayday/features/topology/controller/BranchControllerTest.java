package com.example.drmayday.features.topology.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.topology.dto.BranchResponse;
import com.example.drmayday.features.topology.dto.CreateBranchRequest;
import com.example.drmayday.features.topology.dto.TopologyPageResponse;
import com.example.drmayday.features.topology.dto.UpdateBranchRequest;
import com.example.drmayday.features.topology.service.BranchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = BranchControllerTest.TestWebConfiguration.class)
class BranchControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @Import({BranchController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {
        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http.csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .build();
        }
    }

    private static final String BASE_URL = "/api/v1/branches";

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private BranchService branchService;

    private static BranchResponse branch(long id, boolean active) {
        return new BranchResponse(id, "North clinic", "1 Main Street", "0123456789", active);
    }

    @Nested
    @DisplayName("TOPOLOGY_CREATE_BRANCH")
    class CreateBranch {
        @Test
        @DisplayName("[Happy Path] Valid request — returns created branch")
        void createBranch_validRequest_returnsCreatedBranch() throws Exception {
            when(branchService.createBranch(any(CreateBranchRequest.class))).thenReturn(branch(7L, true));

            mockMvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"branch_name":"North clinic","address":"1 Main Street","phone_number":"0123456789"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.branch_id").value(7))
                    .andExpect(jsonPath("$.data.branch_name").value("North clinic"))
                    .andExpect(jsonPath("$.data.is_active").value(true));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing branch name — returns required-parameter error")
        void createBranch_missingName_returnsBadRequest() throws Exception {
            mockMvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"address\":\"1 Main Street\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
            verify(branchService, never()).createBranch(any());
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void createBranch_serviceFailure_returnsServerError() throws Exception {
            when(branchService.createBranch(any(CreateBranchRequest.class)))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(post(BASE_URL).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"branch_name\":\"North clinic\",\"address\":\"1 Main Street\"}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_LIST_BRANCHES")
    class ListBranches {
        @Test
        @DisplayName("[Happy Path] Filters and pagination — returns page data")
        void getListBranches_queryFilters_returnsPage() throws Exception {
            when(branchService.getListBranches(false, "north", 2, 5))
                    .thenReturn(new TopologyPageResponse<>(List.of(branch(7L, false)), 2, 5, 6, 2));

            mockMvc.perform(get(BASE_URL).param("is_active", "false").param("keyword", "north")
                            .param("page", "2").param("page_size", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].branch_id").value(7))
                    .andExpect(jsonPath("$.data.items[0].is_active").value(false))
                    .andExpect(jsonPath("$.data.page").value(2))
                    .andExpect(jsonPath("$.data.total_items").value(6));
            verify(branchService).getListBranches(false, "north", 2, 5);
        }

        @Test
        @DisplayName("[Alternate Path] No branches — returns empty page")
        void getListBranches_noBranches_returnsEmptyPage() throws Exception {
            when(branchService.getListBranches(null, null, 1, 20))
                    .thenReturn(new TopologyPageResponse<>(List.of(), 1, 20, 0, 0));

            mockMvc.perform(get(BASE_URL))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items").isEmpty());
        }

        @Test
        @DisplayName("[Unhappy Path] Malformed is_active — returns type error")
        void getListBranches_invalidActive_returnsBadRequest() throws Exception {
            mockMvc.perform(get(BASE_URL).param("is_active", "not-boolean"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2002"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void getListBranches_serviceFailure_returnsServerError() throws Exception {
            when(branchService.getListBranches(null, null, 1, 20))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(get(BASE_URL))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_GET_BRANCH")
    class GetBranch {
        @Test
        @DisplayName("[Happy Path] Existing branch — returns branch details")
        void getBranch_existingBranch_returnsDetails() throws Exception {
            when(branchService.getBranch(7L)).thenReturn(branch(7L, true));

            mockMvc.perform(get(BASE_URL + "/7"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.branch_id").value(7))
                    .andExpect(jsonPath("$.data.branch_name").value("North clinic"));
        }

        @Test
        @DisplayName("[Unhappy Path] Branch not found — returns code 3020")
        void getBranch_missingBranch_returnsNotFound() throws Exception {
            when(branchService.getBranch(404L)).thenThrow(new AppException(ErrorCode.BRANCH_NOT_FOUND));

            mockMvc.perform(get(BASE_URL + "/404"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("3020"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void getBranch_serviceFailure_returnsServerError() throws Exception {
            when(branchService.getBranch(7L)).thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(get(BASE_URL + "/7"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_UPDATE_BRANCH")
    class UpdateBranch {
        @Test
        @DisplayName("[Happy Path] Partial update — returns updated branch")
        void updateBranch_validRequest_returnsUpdatedBranch() throws Exception {
            when(branchService.updateBranch(eq(7L), any(UpdateBranchRequest.class))).thenReturn(branch(7L, false));

            mockMvc.perform(put(BASE_URL + "/7").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"branch_name\":\"North clinic\",\"is_active\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.is_active").value(false));
        }

        @Test
        @DisplayName("[Unhappy Path] Empty update — returns required-parameter error")
        void updateBranch_emptyRequest_returnsBadRequest() throws Exception {
            when(branchService.updateBranch(eq(7L), any(UpdateBranchRequest.class)))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));

            mockMvc.perform(put(BASE_URL + "/7").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void updateBranch_serviceFailure_returnsServerError() throws Exception {
            when(branchService.updateBranch(eq(7L), any(UpdateBranchRequest.class)))
                    .thenThrow(new IllegalStateException("service unavailable"));

            mockMvc.perform(put(BASE_URL + "/7").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"is_active\":false}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }

    @Nested
    @DisplayName("TOPOLOGY_DELETE_BRANCH")
    class DeleteBranch {
        @Test
        @DisplayName("[Happy Path] Branch has no references — returns success")
        void deleteBranch_noDependencies_returnsSuccess() throws Exception {
            mockMvc.perform(delete(BASE_URL + "/7"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            verify(branchService).deleteBranch(7L);
        }

        @Test
        @DisplayName("[Unhappy Path] Branch has references — returns conflict")
        void deleteBranch_hasDependencies_returnsConflict() throws Exception {
            doThrow(new AppException(ErrorCode.BRANCH_HAS_DEPENDENCIES))
                    .when(branchService).deleteBranch(7L);

            mockMvc.perform(delete(BASE_URL + "/7"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("2102"));
        }

        @Test
        @DisplayName("[Exception Path] Service fails — returns standard server error")
        void deleteBranch_serviceFailure_returnsServerError() throws Exception {
            doThrow(new IllegalStateException("service unavailable")).when(branchService).deleteBranch(7L);

            mockMvc.perform(delete(BASE_URL + "/7"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("9999"));
        }
    }
}
