package uwlax.cs440.appointmentBooking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import uwlax.cs440.appointmentBooking.model.User;
import uwlax.cs440.appointmentBooking.repository.UserRepository;
import uwlax.cs440.appointmentBooking.service.AppointmentService;
import uwlax.cs440.appointmentBooking.service.UserService;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AppointmentService appointmentService;

    @Test
    void deletedUserCannotLogIn() {
        User user = user("User", false);
        when(userRepository.findByUsername("jane")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hash")).thenReturn(true);

        assertThat(service().userLogin("jane", "password123")).isEmpty();
        assertThat(service().isDeactivatedAccountLogin("jane", "password123")).isTrue();
    }

    @Test
    void wrongPasswordDoesNotIdentifyDeactivatedAccount() {
        User user = user("User", false);
        when(userRepository.findByUsername("jane")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hash")).thenReturn(false);

        assertThat(service().isDeactivatedAccountLogin("jane", "wrong-password")).isFalse();
    }

    @Test
    void deleteAccountSoftDeletesAndCancelsFutureAppointments() {
        User user = user("User", true);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(appointmentService.cancelFutureBookingsForUser(5L, "Jane Doe")).thenReturn(2);

        int cancelled = service().deleteAccount(5L);

        assertThat(cancelled).isEqualTo(2);
        assertThat(user.isActive()).isFalse();
        verify(userRepository).save(user);
        verify(userRepository, never()).delete(user);
    }

    @Test
    void deleteAccountRejectsNonCustomersAndAlreadyDeleted() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user("Admin", true)));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user("User", false)));

        assertThatThrownBy(() -> service().deleteAccount(1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service().deleteAccount(2L))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void setActiveDeactivatesCustomerThroughDeleteFlow() {
        User user = user("User", true);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(appointmentService.cancelFutureBookingsForUser(5L, "Jane Doe")).thenReturn(2);

        service().setActive(5L, false);

        assertThat(user.isActive()).isFalse();
        verify(appointmentService).cancelFutureBookingsForUser(5L, "Jane Doe");
        verify(userRepository).save(user);
    }

    @Test
    void setActiveReactivatesAccountWithoutRestoringAppointments() {
        User user = user("User", false);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        service().setActive(5L, true);

        assertThat(user.isActive()).isTrue();
        verify(userRepository).save(user);
        verify(appointmentService, never()).cancelFutureBookingsForUser(anyLong(), anyString());
    }

    @Test
    void searchUsersTrimsFiltersAndAppliesStatus() {
        when(userRepository.searchUsers("Jane Doe", "Service Provider", false)).thenReturn(List.of());

        assertThat(service().searchUsers(" Jane Doe ", " Service Provider ", "inactive")).isEmpty();

        verify(userRepository).searchUsers("Jane Doe", "Service Provider", false);
    }

    private UserService service() {
        return new UserService(userRepository, passwordEncoder, appointmentService);
    }

    private User user(String role, boolean active) {
        User user = new User();
        user.setFirstName("Jane");
        user.setLastName("Doe");
        user.setUsername("jane");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setActive(active);
        return user;
    }
}
