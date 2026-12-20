import java.time.LocalDateTime;
import java.util.*;

// One shared coordinator for the online and reception routes.
public class Visit {
    private final AppointmentSystem system;
    private final Map<String,Client> clients = new HashMap<>();
    private final Set<Integer> pending = new LinkedHashSet<>();
    private final Set<Integer> review = new LinkedHashSet<>();

    public Visit(AppointmentSystem s) {
        system = Objects.requireNonNull(s);
    }

    public synchronized BookingResult submit(Client c, String service,
            String route, List<LocalDateTime> choices) {
        if (c == null || !c.valid() || choices == null || choices.isEmpty())
            return new BookingResult(null, "Invalid request", false);
        Client known = clients.get(c.id);
        if (known != null && (!known.name.equals(c.name)
                || !known.contact.equals(c.contact)))
            return new BookingResult(null, "Verify identity", false);
        Client patient = known == null ? c : known;
        for (LocalDateTime t : choices) {
            BookingResult r = system.requestAppointment(
                    patient, service, t, route);
            if ("No slot".equals(r.message)) continue;
            if (r.success()) {
                clients.putIfAbsent(patient.id, patient);
                if (!r.notified) pending.add(r.appointment.id);
                review.add(r.appointment.id);
            }
            return r;
        }
        return new BookingResult(null, "No slot", false);
    }

    // Separate staff step. Never return a summary to the booking caller.
    public synchronized Optional<String> history(int id, boolean staff) {
        if (!staff) throw new SecurityException("Access denied");
        Appointment a = system.appointments().stream()
                .filter(x -> x.id == id).findFirst().orElseThrow();
        Optional<String> data = system.records().getSummary(a.client.id, staff);
        if (data.isPresent()) review.remove(id);
        return data;
    }

    public synchronized Set<Integer> followUp() { return Set.copyOf(pending); }
    public synchronized Set<Integer> toReview() { return Set.copyOf(review); }
}
