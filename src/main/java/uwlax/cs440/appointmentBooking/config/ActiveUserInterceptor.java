package uwlax.cs440.appointmentBooking.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import uwlax.cs440.appointmentBooking.model.User;
import uwlax.cs440.appointmentBooking.repository.UserRepository;

/** Ends the session of any logged-in user whose account has been soft-deleted. */
@Component
public class ActiveUserInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;

    public ActiveUserInterceptor(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            return true;
        }
        long userId = ((Number) session.getAttribute("userId")).longValue();
        boolean active = userRepository.findById(userId).map(User::isActive).orElse(false);
        if (!active) {
            session.invalidate();
            response.sendRedirect("/login");
            return false;
        }
        return true;
    }
}
