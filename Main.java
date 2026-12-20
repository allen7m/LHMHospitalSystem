import java.util.*;
import java.time.*;

public class Main {
    public static void main(String[] args) {
        AppointmentSystem s = new AppointmentSystem(new EmailChannel());
        Client c = new Client("C1", "Sample Patient", "patient@example.test");
        Practitioner p = new Practitioner("P1", "General");
        LocalDateTime time = LocalDateTime.of(2030, 1, 10, 10, 0);
        s.addSlot(p, time);
        BookingResult r = s.requestAppointment(c, "General", time, "online");
        System.out.println(r.message);
        System.out.println("Appointments: " + s.appointments().size());
    }
}
class Client {
    final String id, name, contact;
    Client(String id, String name, String contact) {
        this.id = id; this.name = name; this.contact = contact;
    }
    boolean valid() {
        return id != null && !id.isBlank() && name != null && !name.isBlank()
            && contact != null && !contact.isBlank();
    }
}
class Practitioner {
    final String id, specialty;
    Practitioner(String id, String specialty) {
        this.id = id; this.specialty = specialty;
    }
}
class PractitionerSlot {
    final Practitioner practitioner;
    final LocalDateTime time;
    PractitionerSlot(Practitioner p, LocalDateTime t) {
        practitioner = p; time = t;
    }
}
class TreatmentCourse {
    final Client client;
    final String status = "OPEN";
    TreatmentCourse(Client c) { client = c; }
}
class Appointment {
    final int id;
    final Client client;
    final Practitioner practitioner;
    final LocalDateTime time;
    final TreatmentCourse course;
    final String status = "CONFIRMED";
    Appointment(int id, Client c, Practitioner p, LocalDateTime t) {
        this.id = id; client = c; practitioner = p; time = t;
        course = new TreatmentCourse(c);
    }
}
class MedicalRecord {
    private final Map<String,String> summaries = new HashMap<>();
    void put(String id, String summary) { summaries.put(id, summary); }
    Optional<String> getSummary(String id, boolean authorised) {
        if (!authorised) throw new SecurityException("Access denied");
        return Optional.ofNullable(summaries.get(id));
    }
}
interface DeliveryChannel {
    boolean deliver(String destination, String message);
}
class EmailChannel implements DeliveryChannel {
    public boolean deliver(String destination, String message) {
        return destination.contains("@"); // simulated delivery only
    }
}
class SMSChannel implements DeliveryChannel {
    public boolean deliver(String destination, String message) {
        return destination.matches("[+0-9]{7,15}"); // simulated delivery
    }
}
abstract class Notification {
    private final DeliveryChannel channel;
    Notification(DeliveryChannel channel) { this.channel = channel; }
    boolean send(String destination, Appointment a) {
        return channel.deliver(destination, message(a));
    }
    abstract String message(Appointment a);
}
class AppointmentNotification extends Notification {
    AppointmentNotification(DeliveryChannel c) { super(c); }
    String message(Appointment a) { return "Appointment " + a.id + " confirmed"; }
}
class BookingResult {
    final Appointment appointment;
    final String message;
    final boolean notified;
    BookingResult(Appointment a, String m, boolean n) {
        appointment = a; message = m; notified = n;
    }
    boolean success() { return appointment != null; }
}
interface IBooking {
    BookingResult requestAppointment(Client c, String service,
        LocalDateTime time, String route);
}
class AppointmentSystem implements IBooking {
    private final List<PractitionerSlot> slots = new ArrayList<>();
    private final List<Appointment> bookings = new ArrayList<>();
    private final Notification notification;
    private final MedicalRecord records = new MedicalRecord();
    AppointmentSystem(DeliveryChannel channel) {
        notification = new AppointmentNotification(channel);
    }
    public synchronized void addSlot(Practitioner p, LocalDateTime t) {
        slots.add(new PractitionerSlot(p, t));
    }
    public synchronized List<Appointment> appointments() {
        return List.copyOf(bookings);
    }
    public MedicalRecord records() { return records; }
    public synchronized Optional<Practitioner> checkAvailability(
        String service, LocalDateTime time) {
        return slots.stream().filter(s -> s.time.equals(time)
            && s.practitioner.specialty.equals(service)
            && bookings.stream().noneMatch(a -> a.time.equals(time)
                && a.practitioner.id.equals(s.practitioner.id)))
            .map(s -> s.practitioner).findFirst();
    }
    public synchronized BookingResult requestAppointment(Client c,
        String service, LocalDateTime time, String route) {
        if (c == null || !c.valid() || service == null || service.isBlank()
            || time == null || !("online".equals(route) || "walk-in".equals(route)))
            return new BookingResult(null, "Invalid request", false);
        if (bookings.stream().anyMatch(a -> a.client.id.equals(c.id)
            && a.time.equals(time)))
            return new BookingResult(null, "Duplicate request", false);
        Optional<Practitioner> p = checkAvailability(service, time);
        if (p.isEmpty()) return new BookingResult(null, "No slot", false);
        Appointment a = new Appointment(bookings.size()+1, c, p.get(), time);
        bookings.add(a);
        boolean sent;
        try { sent = notification.send(c.contact, a); }
        catch (RuntimeException ex) { sent = false; }
        return new BookingResult(a, sent ? "Confirmed" : "Confirmed; notification pending", sent);
    }
}
