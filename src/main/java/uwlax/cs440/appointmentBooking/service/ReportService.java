package uwlax.cs440.appointmentBooking.service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import uwlax.cs440.appointmentBooking.model.Appointment;
import uwlax.cs440.appointmentBooking.model.User;
import uwlax.cs440.appointmentBooking.repository.AppointmentRepository;
import uwlax.cs440.appointmentBooking.repository.UserRepository;

/**
 * SERVICE LAYER: builds the admin user report.
 * Called by: AdminController. Calls: AppointmentRepository, UserRepository.
 */
@Service
public class ReportService {

    /** One checkbox in the "select months" popup. value looks like "2026-11". */
    public record MonthOption(String value, String label) {}

    /** One user's line in the report. */
    public record UserReportRow(long userId, String name, String username, String role, boolean active,
                                Map<String, Long> bookedByCategory,
                                long totalBooked, long cancelled) {}

    public record UserReport(List<String> months, List<String> categories,
                             List<UserReportRow> rows) {}

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;

    public ReportService(AppointmentRepository appointmentRepository,
                         UserRepository userRepository) {
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
    }

    /** The last 12 months, newest first, for the popup checkboxes. */
    public List<MonthOption> monthOptions() {
        YearMonth now = YearMonth.now();
        List<MonthOption> options = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            YearMonth ym = now.minusMonths(i);
            String label = ym.getMonth().getDisplayName(TextStyle.FULL, Locale.US) + " " + ym.getYear();
            options.add(new MonthOption(ym.toString(), label));
        }
        return options;
    }

    public UserReport generateUserReport(List<String> monthValues) {
        if (monthValues == null || monthValues.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one month.");
        }

        TreeSet<YearMonth> months = new TreeSet<>();
        try {
            for (String m : monthValues) {
                months.add(YearMonth.parse(m));
            }
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid month selection.");
        }

        // One query covering earliest..latest month, then keep only the chosen months
        LocalDateTime start = months.first().atDay(1).atStartOfDay();
        LocalDateTime end = months.last().plusMonths(1).atDay(1).atStartOfDay();

        Map<Long, List<Appointment>> byUser = appointmentRepository
                .findByBookedTrueAndTimeBetween(start, end).stream()
                .filter(a -> months.contains(YearMonth.from(a.getTime())))
                .collect(Collectors.groupingBy(Appointment::getUserId));

        List<UserReportRow> rows = new ArrayList<>();
        for (User user : userRepository.findByRoleIn(List.of("User", "Service Provider", "Admin"))) {
            List<Appointment> mine = byUser.getOrDefault(user.getUserId(), List.of());

            Map<String, Long> byCategory = new LinkedHashMap<>();
            for (String category : ServiceCategories.ALL) {
                byCategory.put(category, mine.stream()
                        .filter(a -> !a.isCancelled() && category.equals(a.getCategory()))
                        .count());
            }
            long totalBooked = mine.stream().filter(a -> !a.isCancelled()).count();
            long cancelled = mine.stream().filter(Appointment::isCancelled).count();

            rows.add(new UserReportRow(user.getUserId(),
                    user.getFirstName() + " " + user.getLastName(),
                    user.getUsername(), user.getRole(), user.isActive(),
                    byCategory, totalBooked, cancelled));
        }
        rows.sort(Comparator.comparing(UserReportRow::name, String.CASE_INSENSITIVE_ORDER));

        List<String> monthLabels = months.stream()
                .map(ym -> ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.US) + " " + ym.getYear())
                .toList();

        return new UserReport(monthLabels, ServiceCategories.ALL, rows);
    }
}

