package uwlax.cs440.appointmentBooking.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uwlax.cs440.appointmentBooking.model.User;
import uwlax.cs440.appointmentBooking.repository.UserRepository;
import java.util.List;
import java.util.Optional;

/**
 * SERVICE LAYER: the business logic. The "rules" of the app live here.
 *
 * Called by: UserController.
 * Calls: UserRepository (inject it through the constructor).
 *
 * What belongs here:
 *  - Registering users and providers (set the role, hash the password with
 *    BCrypt, reject usernames that already exist, set active = true)
 *  - Authenticating a login (find by username, compare the password to the hash)
 *  - Any check that decides whether something is allowed
 *
 * What does NOT belong here:
 *  - Reading request parameters, choosing which page to show, redirects
 *    (that is the controller's job)
 *  - Writing SQL or query logic (that is the repository's job)
 *
 * Tip: throw an exception or return an empty result when something fails
 * (e.g. username taken), and let the controller decide what the user sees.
 */
@Service
public class UserService {

    // Password must be more than 7 characters
    private static final int MIN_PASSWORD_LENGTH = 7;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppointmentService appointmentService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AppointmentService appointmentService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.appointmentService = appointmentService;
    }

    public Optional<User> userLogin(String username, String password){
        Optional<User> found = userRepository.findByUsername(username);

        if (found.isPresent()
                && found.get().isActive()
                && passwordEncoder.matches(password, found.get().getPasswordHash())) {
            return found;
        }
        return Optional.empty();
    }

    public boolean isDeactivatedAccountLogin(String username, String password) {
        Optional<User> found = userRepository.findByUsername(username);
        return found.isPresent()
                && !found.get().isActive()
                && passwordEncoder.matches(password, found.get().getPasswordHash());
    }

    /**
     * Registers a new customer account.
     *
     * @throws IllegalArgumentException if the password is too short or the
     *                                  username is already taken; the message
     *                                  is written to be shown to the user as-is.
     */
    public User registerUser(String firstName, String lastName, String username, String password) {
        if (password == null || password.length() <= MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be more than 7 characters.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required.");
        }
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("That username is already taken.");
        }

        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole("User");
        user.setActive(true);

        return userRepository.save(user);
    }
    /* searches for all user accounts */
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getById(long id) {
        return userRepository.findById(id).orElse(null);
    }

    public List<User> searchUsers(String name, String role, String status) {
        String normalizedName = name == null ? "" : name.trim();
        String normalizedRole = role == null ? "" : role.trim();
        Boolean active = null;
        if ("active".equalsIgnoreCase(status)) {
            active = true;
        } else if ("inactive".equalsIgnoreCase(status)) {
            active = false;
        }
        return userRepository.searchUsers(normalizedName, normalizedRole, active);
    }

    /**
     * Soft-deletes a customer account and cancels their future bookings.
     *
     * @return number of appointments cancelled
     * @throws IllegalArgumentException when the account cannot be deleted
     */
    @Transactional
    public int deleteAccount(long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("That user does not exist."));
        if (!"User".equals(user.getRole())) {
            throw new IllegalArgumentException("Only customer accounts can be deleted.");
        }
        if (!user.isActive()) {
            throw new IllegalArgumentException("That account has already been deleted.");
        }

        int cancelled = appointmentService.cancelFutureBookingsForUser(
                userId, user.getFirstName() + " " + user.getLastName());

        user.setActive(false);
        userRepository.save(user);
        return cancelled;
    }

    /**
     * Admin deactivates (false) or reactivates (true) an account.
     * Deactivating a customer goes through deleteAccount(), so their future
     * bookings are cancelled and the providers are notified, exactly like a
     * self-service delete. Reactivating just flips the account back on.
     */
    @Transactional
    public void setActive(long userId, boolean active) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("That user does not exist."));

        if (!active && user.isActive() && "User".equals(user.getRole())) {
            deleteAccount(userId);
            return;
        }

        user.setActive(active);
        userRepository.save(user);
    }
}
