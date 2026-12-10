package uwlax.cs440.appointmentBooking.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpSession;
import uwlax.cs440.appointmentBooking.model.Appointment;
import uwlax.cs440.appointmentBooking.model.ServiceProvider;
import uwlax.cs440.appointmentBooking.model.User;
import uwlax.cs440.appointmentBooking.service.AppointmentService;
import uwlax.cs440.appointmentBooking.service.NotificationService;
import uwlax.cs440.appointmentBooking.service.ReportService;
import uwlax.cs440.appointmentBooking.service.UserService;

/**
 * CONTROLLER LAYER: handles web requests and decides what the user sees next.
 *
 * Called by: the browser (links and form submissions).
 * Calls: UserService (inject it through the constructor).
 *
 * Request flow:
 *   Browser -> UserController -> UserService -> UserRepository -> database
 *   and the result travels back up the same way.
 *
 * What belongs here:
 *  - GET methods that show a page (login, register as user, register as provider)
 *  - POST methods that receive form data (@RequestParam or a form object),
 *    pass it to the service, then redirect or show an error
 *  - Session handling after a successful login
 *
 * What does NOT belong here:
 *  - Password hashing, duplicate checks, or role rules (service)
 *  - Any direct call to UserRepository (always go through the service)
 *
 * Keep each URL in only one controller so mappings never collide.
 * Routes: /login, /register/user, /register/provider
 */
@Controller
public class AdminController {
    private final UserService userService;
    private final AppointmentService appointmentService;
    private final NotificationService notificationService;
    private final ReportService reportService;

    public AdminController(UserService userService,
                           AppointmentService appointmentService,
                           NotificationService notificationService,
                           ReportService reportService){
        this.userService = userService;
        this.appointmentService = appointmentService;
        this.notificationService = notificationService;
        this.reportService = reportService;
    }

    @GetMapping("/adminHome")
    public String showAdminHome(HttpSession session, Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }

        long userID = (long) session.getAttribute("userId");

        List<Appointment> appointments = appointmentService.getUpcomingCustomerBookingsInOrder(userID);

        model.addAttribute("appointments", appointments);

        return "adminHome";
    }

    @GetMapping("/adminSchedAppt")
    public String amdinSchedAppt(@RequestParam(required = false) String category,
                                @RequestParam(required = false) String providerName,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                LocalDate date,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                                LocalTime startTime,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                                LocalTime endTime,
                                HttpSession session,
                                Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }

        addSearchResults(model, category, providerName, date, startTime, endTime);
        return "adminSchedAppt";
    }

    @PostMapping("/adminBookSlot/{id}")
    public String bookSlot(@PathVariable long id,
                           @RequestParam(required = false) String category,
                           @RequestParam(required = false) String providerName,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                           LocalDate date,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                           LocalTime startTime,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                           LocalTime endTime,
                           HttpSession session,
                           Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }
        long userId = (long) session.getAttribute("userId");

        try {
            appointmentService.bookSlot(id, userId);
        } catch (IllegalStateException ex) {
            model.addAttribute("error", ex.getMessage());
            addSearchResults(model, category, providerName, date, startTime, endTime);
            return "adminSchedAppt";
        }

        UriComponentsBuilder redirect = UriComponentsBuilder.fromPath("/adminSchedAppt")
                .queryParam("booked", "1");
        addQueryParam(redirect, "category", category);
        addQueryParam(redirect, "providerName", providerName);
        addQueryParam(redirect, "date", date);
        addQueryParam(redirect, "startTime", startTime);
        addQueryParam(redirect, "endTime", endTime);
        return "redirect:" + redirect.toUriString();
    }

    private void addSearchResults(Model model, String category, String providerName,
                                  LocalDate date, LocalTime startTime, LocalTime endTime) {
        List<Appointment> slots = appointmentService.searchOpenSlots(
                category, providerName, date, startTime, endTime);
        Map<Long, ServiceProvider> providerProfiles = appointmentService.getProviderProfiles(slots);
        model.addAttribute("slots", slots);
        model.addAttribute("providerProfiles", providerProfiles);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("providerName", providerName);
        model.addAttribute("selectedDate", date);
        model.addAttribute("startTime", startTime);
        model.addAttribute("endTime", endTime);
    }

    private void addQueryParam(UriComponentsBuilder builder, String name, Object value) {
        if (value != null && !value.toString().isBlank()) {
            builder.queryParam(name, value);
        }
    }

    @GetMapping("/adminApptHistory")
    public String adminApptHistory(HttpSession session, Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }

        long userID = (long) session.getAttribute("userId");

        List<Appointment> appointments = appointmentService.getPastCustomerBookingsInOrder(userID);

        model.addAttribute("appointments", appointments);

        return "adminApptHistory";
    }

    @GetMapping("/adminAllAppts")
    public String adminAllAppts(@RequestParam(required = false) String category,
                                @RequestParam(required = false) String providerName,
                                @RequestParam(required = false) String userName,
                                @RequestParam(required = false) Boolean showUnbooked,
                                @RequestParam(required = false) Boolean showCancelled,
                                @RequestParam(required = false) Boolean showPast,
                                @RequestParam(required = false) Boolean showInactive,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                LocalDate date,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                                LocalTime startTime,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
                                LocalTime endTime,
                                HttpSession session,
                                Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }

        // AI generated section so that the checkboxes are all checked by default when you first load the page
        // but still saves which checkboxes were unchecked between searches

        boolean firstLoad =
                showUnbooked == null &&
                        showCancelled == null &&
                        showPast == null &&
                        showInactive == null;

        if (firstLoad) {
            showUnbooked = true;
            showCancelled = true;
            showPast = true;
            showInactive = true;
        }
        else {
            showUnbooked = showUnbooked != null;
            showCancelled = showCancelled != null;
            showPast = showPast != null;
            showInactive = showInactive != null;
        }

        List<Appointment> appointments = appointmentService.searchAllAppointments(null, category, providerName, date, startTime, endTime );

        Map<Long, User> userProfiles = userService.getAllUsers().stream().collect(Collectors.toMap(User::getUserId, user -> user));

        Map<Long, ServiceProvider> providerProfiles = appointmentService.getProviderProfiles(appointments);

        if (userName != null && !userName.isBlank()) {
            String search = userName.trim().toLowerCase();

            appointments = appointments.stream().filter(appt -> {
                User user = userProfiles.get(appt.getUserId());

                if (user == null) {
                    return false;
                }

                String fullName = (user.getFirstName() + " " + user.getLastName()).toLowerCase();

                return fullName.contains(search);
            }).toList();
        }

        if (!showUnbooked) {
            appointments = appointments.stream().filter(Appointment::isBooked).toList();
        }

        if (!showCancelled) {
            appointments = appointments.stream().filter(a -> !a.isCancelled()).toList();
        }

        if (!showPast) {
            appointments = appointments.stream().filter(a -> a.getTime().isAfter(java.time.LocalDateTime.now())).toList();
        }

        if (!showInactive) {

            appointments = appointments.stream().filter(appt -> {
                // Active appointments are always shown
                if (!appt.isCancelled()) {
                    return true;
                }

                User user = userProfiles.get(appt.getUserId());

                boolean inactiveUser = user != null && !user.isActive();

                ServiceProvider provider = providerProfiles.get(appt.getServiceProviderId());

                boolean inactiveProvider = provider != null && provider.getUser() != null && !provider.getUser().isActive();

                return !(inactiveUser || inactiveProvider);
            }).toList();
        }

        model.addAttribute("appointments", appointments);
        model.addAttribute("providerProfiles", providerProfiles);
        model.addAttribute("userProfiles", userProfiles);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("providerName", providerName);
        model.addAttribute("selectedDate", date);
        model.addAttribute("startTime", startTime);
        model.addAttribute("endTime", endTime);
        model.addAttribute("userName", userName);
        model.addAttribute("showUnbooked", showUnbooked);
        model.addAttribute("showCancelled", showCancelled);
        model.addAttribute("showPast", showPast);
        model.addAttribute("showInactive", showInactive);

        return "adminAllAppts";

    }

// ------------------------------------------------------------
// REPORTS
// ------------------------------------------------------------

    @GetMapping("/adminReports")
    public String adminReports(@RequestParam(required = false) List<String> months,
                               @RequestParam(required = false) String period,
                               HttpSession session,
                               Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }

        model.addAttribute("monthOptions", reportService.monthOptions());

        // No months in the URL = first visit, so just show the button
        if (months != null && !months.isEmpty()) {
            try {
                model.addAttribute("userReport", reportService.generateUserReport(months));
            } catch (IllegalArgumentException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        } else if(period != null && !period.isBlank()) {
            try {
                model.addAttribute("appointmentReport",reportService.generateAppointmentReport(period));
            } catch (IllegalArgumentException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }

        return "adminReports";
    }

    // ------------------------------------------------------------
    // MANAGE USERS
    // ------------------------------------------------------------

    @GetMapping("/adminUsers")
    public String adminUsers(@RequestParam(required = false) String name,
                             @RequestParam(required = false) String role,
                             @RequestParam(required = false) String status,
                             HttpSession session,
                             Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }
        model.addAttribute("users", userService.searchUsers(name, role, status));
        model.addAttribute("name", name);
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        return "adminUsers";
    }

    @PostMapping("/adminUsers/{id}/active")
    public String setUserActive(@PathVariable long id,
                                @RequestParam boolean active,
                                @RequestParam(required = false) String name,
                                @RequestParam(required = false) String role,
                                @RequestParam(required = false) String status,
                                HttpSession session,
                                RedirectAttributes redirectAttributes) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }
        long adminId = ((Number) session.getAttribute("userId")).longValue();
        if (id == adminId) {
            redirectAttributes.addFlashAttribute("error", "You cannot deactivate your own account.");
        } else {
            try {
                userService.setActive(id, active);
            } catch (IllegalArgumentException ex) {
                redirectAttributes.addFlashAttribute("error", ex.getMessage());
            }
        }

        // keep the admin's current search after the click
        UriComponentsBuilder redirect = UriComponentsBuilder.fromPath("/adminUsers");
        addQueryParam(redirect, "name", name);
        addQueryParam(redirect, "role", role);
        addQueryParam(redirect, "status", status);
        return "redirect:" + redirect.toUriString();
    }

// ------------------------------------------------------------
    // NOTIFICATIONS
    // ------------------------------------------------------------

    @GetMapping("/adminNotifications")
    public String notifications(HttpSession session, Model model) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }
        long userId = (long) session.getAttribute("userId");
        model.addAttribute("notifications", notificationService.getNotifications(userId));
        return "adminNotifications";
    }
    @PostMapping("/adminNotifications/markChecked")
    public String markChecked(HttpSession session) {
        if (!"Admin".equals(session.getAttribute("role"))) {
            return "redirect:/login";
        }
        notificationService.markAllChecked((long) session.getAttribute("userId"));
        return "redirect:/adminNotifications";
    }
}