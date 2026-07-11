package com.ardkyer.borrowme;

import com.ardkyer.borrowme.config.SecurityConfig;
import com.ardkyer.borrowme.controller.ReservationController;
import com.ardkyer.borrowme.dto.reservation.ReservationAction;
import com.ardkyer.borrowme.dto.reservation.ReservationResponse;
import com.ardkyer.borrowme.entity.Reservation;
import com.ardkyer.borrowme.entity.User;
import com.ardkyer.borrowme.exception.ForbiddenOperationException;
import com.ardkyer.borrowme.exception.DomainConflictException;
import com.ardkyer.borrowme.security.JwtAuthenticationFilter;
import com.ardkyer.borrowme.security.JwtTokenProvider;
import com.ardkyer.borrowme.service.ReservationService;
import com.ardkyer.borrowme.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = ReservationController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {SecurityConfig.class, JwtAuthenticationFilter.class}
        )
)
class ReservationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    ReservationService reservationService;

    @MockBean
    UserService userService;

    @MockBean
    JwtTokenProvider jwtTokenProvider;

    @Test
    @WithMockUser(username = "borrower@test.com")
    @DisplayName("인증 사용자로 대여를 요청하면 201과 상세 URL을 반환")
    void createReservationUsesAuthenticatedActor() throws Exception {
        User borrower = user(2L, "borrower@test.com");
        given(userService.findByUsername("borrower@test.com")).willReturn(borrower);
        given(reservationService.createReservation(eq(1L), eq(borrower), any()))
                .willReturn(response(10L, Reservation.ReservationStatus.REQUESTED));

        mockMvc.perform(post("/api/products/1/reservations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/reservations/10"))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.allowedActions[0]").value("CANCEL"));
    }

    @Test
    @WithMockUser(username = "borrower@test.com")
    @DisplayName("수량 검증 실패는 일관된 400 계약으로 반환")
    void invalidQuantityReturnsValidationContract() throws Exception {
        mockMvc.perform(post("/api/products/1/reservations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @WithMockUser(username = "outsider@test.com")
    @DisplayName("비관계자 조회는 403 계약으로 반환")
    void unrelatedUserGetsForbiddenContract() throws Exception {
        User outsider = user(3L, "outsider@test.com");
        given(userService.findByUsername("outsider@test.com")).willReturn(outsider);
        given(reservationService.getReservation(10L, outsider))
                .willThrow(new ForbiddenOperationException("이 대여 요청을 볼 권한이 없습니다."));

        mockMvc.perform(get("/api/reservations/10"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @WithMockUser(username = "owner@test.com")
    @DisplayName("허용되지 않은 상태 전이는 409 계약으로 반환")
    void invalidTransitionGetsConflictContract() throws Exception {
        User owner = user(1L, "owner@test.com");
        given(userService.findByUsername("owner@test.com")).willReturn(owner);
        given(reservationService.performAction(
                10L, owner, ReservationAction.MARK_BORROWED, null
        )).willThrow(new DomainConflictException("현재 상태에서 인도할 수 없습니다."));

        mockMvc.perform(post("/api/reservations/10/actions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"MARK_BORROWED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    private ReservationResponse response(Long id, Reservation.ReservationStatus status) {
        return new ReservationResponse(
                id,
                1L,
                "카메라",
                2L,
                "borrower@test.com",
                1L,
                "owner@test.com",
                2,
                status,
                3,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(ReservationAction.CANCEL),
                List.of()
        );
    }

    private User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }
}
