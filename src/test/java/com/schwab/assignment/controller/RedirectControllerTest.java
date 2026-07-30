package com.schwab.assignment.controller;

import com.schwab.assignment.config.SecurityConfig;
import com.schwab.assignment.exception.BadRequestException;
import com.schwab.assignment.exception.GlobalExceptionHandler;
import com.schwab.assignment.exception.GoneException;
import com.schwab.assignment.exception.NotFoundException;
import com.schwab.assignment.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = RedirectController.class, properties = "app.rate-limit.enabled=false")
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class RedirectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    @Test
    void redirect_shouldReturnFoundWithLocationHeader() throws Exception {
        // Arrange
        when(urlService.resolve("abc12345")).thenReturn("https://www.schwab.com");

        // Act + Assert
        mockMvc.perform(get("/abc12345"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", endsWith("https://www.schwab.com")));
    }

    @Test
    void redirect_shouldReturnBadRequestWhenServiceRejectsCode() throws Exception {
        // Arrange
        when(urlService.resolve("bad-code")).thenThrow(new BadRequestException("Short code is required."));

        // Act + Assert
        mockMvc.perform(get("/bad-code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Short code is required."));
    }

    @Test
    void redirect_shouldReturnNotFoundWhenCodeMissing() throws Exception {
        // Arrange
        when(urlService.resolve("missing01")).thenThrow(new NotFoundException("Short URL not found."));

        // Act + Assert
        mockMvc.perform(get("/missing01"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Short URL not found."));
    }

    @Test
    void redirect_shouldReturnGoneWhenCodeExpired() throws Exception {
        // Arrange
        when(urlService.resolve("expired01")).thenThrow(new GoneException("Short URL has expired."));

        // Act + Assert
        mockMvc.perform(get("/expired01"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.status").value(410))
                .andExpect(jsonPath("$.message").value("Short URL has expired."));
    }
}
