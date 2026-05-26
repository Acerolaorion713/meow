package com.meow.common.exception

import com.meow.common.api.ApiResponse
import org.junit.jupiter.api.Test
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GlobalExceptionHandlerTest.ErrorProbeController::class)
class GlobalExceptionHandlerTest {
    @Autowired private lateinit var mockMvc: MockMvc

    @Test
    @WithMockUser
    fun invalidJsonBodyShouldReturnRequestBodyInvalid() {
        mockMvc.perform(
            post("/test/errors/body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"),
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.REQUEST_BODY_INVALID))
    }

    @Test
    @WithMockUser
    fun invalidQueryParamShouldReturnParamInvalid() {
        mockMvc.perform(get("/test/errors/query").param("number", "abc"))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.PARAM_INVALID))
    }

    @Test
    @WithMockUser
    fun methodNotAllowedShouldReturnFiveDigitCode() {
        mockMvc.perform(post("/test/errors/query"))
            .andExpect(status().isMethodNotAllowed)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.METHOD_NOT_ALLOWED))
    }

    @Test
    @WithMockUser
    fun noRouteShouldReturnUnifiedNotFound() {
        mockMvc.perform(get("/test/errors/no-route"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value(ApiErrorCodes.NOT_FOUND))
    }

    @Test
    @WithMockUser
    fun businessExceptionCodesShouldMapToMatchingHttpStatus() {
        assertBusinessCode(ApiErrorCodes.COMMENT_CONTENT_INVALID, 400)
        assertBusinessCode(ApiErrorCodes.COMMENT_PARENT_INVALID, 400)
        assertBusinessCode(ApiErrorCodes.SELF_OPERATION_NOT_ALLOWED, 400)
        assertBusinessCode(ApiErrorCodes.PROGRESS_PAYLOAD_INVALID, 400)
        assertBusinessCode(ApiErrorCodes.MULTIPART_INCOMPLETE, 409)
        assertBusinessCode(ApiErrorCodes.SIZE_MISMATCH, 409)
        assertBusinessCode(ApiErrorCodes.HASH_MISMATCH, 409)
        assertBusinessCode(ApiErrorCodes.UPLOAD_SESSION_EXPIRED, 409)
        assertBusinessCode(ApiErrorCodes.UPLOAD_NOT_COMPLETED, 409)
        assertBusinessCode(ApiErrorCodes.PROGRESS_STATE_INVALID, 409)
        assertBusinessCode(ApiErrorCodes.UPLOAD_INIT_FAILED, 500)
        assertBusinessCode(ApiErrorCodes.IO_ERROR, 500)
        assertBusinessCode(ApiErrorCodes.NOT_FOUND, 404)
        assertBusinessCode(ApiErrorCodes.FORBIDDEN, 403)
        assertBusinessCode(ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code, 409)
        assertBusinessCode(ErrorCode.STORAGE_SIZE_MISMATCH.code, 409)
        assertBusinessCode(ErrorCode.STORAGE_HASH_MISMATCH.code, 409)
    }

    private fun assertBusinessCode(code: Int, status: Int) {
        mockMvc.perform(get("/test/errors/business/$code"))
            .andExpect(status().`is`(status))
            .andExpect(jsonPath("$.code").value(code))
    }

    @RestController
    @RequestMapping("/test/errors")
    class ErrorProbeController {
        @PostMapping("/body")
        fun body(@RequestBody body: ProbeBody): ApiResponse<ProbeBody> = ApiResponse.success(body)

        @GetMapping("/query")
        fun query(@RequestParam number: Int): ApiResponse<Int> = ApiResponse.success(number)

        @GetMapping("/business/{code}")
        fun business(@PathVariable code: Int): ApiResponse<Void> {
            throw BusinessException(code, "business error")
        }
    }

    data class ProbeBody(val value: Int)
}
