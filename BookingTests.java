import java.time.*;
import java.util.concurrent.*;
public class BookingTests {
    static int passed;
    static final LocalDateTime T = LocalDateTime.of(2030,1,10,10,0);
    static final Client C = new Client("C1","Sample","a@example.test");
    static AppointmentSystem setup(DeliveryChannel ch) {
        AppointmentSystem s = new AppointmentSystem(ch);
        s.addSlot(new Practitioner("P1","General"), T);
        return s;
    }
    static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        passed++; System.out.println("PASS: " + name);
    }
    public static void main(String[] args) throws Exception {
        AppointmentSystem s = setup(new EmailChannel());
        BookingResult r = s.requestAppointment(C,"General",T,"online");
        check("T01 valid booking", r.success() && r.notified && s.appointments().size()==1);
        check("T02 course created", r.appointment.course.client == C && r.appointment.course.status.equals("OPEN"));
        check("T03 duplicate rejected", !s.requestAppointment(C,"General",T,"online").success() && s.appointments().size()==1);
        check("T04 occupied slot rejected", !s.requestAppointment(new Client("C2","Other","b@example.test"),"General",T,"walk-in").success());
        s = setup(new EmailChannel());
        check("T05 invalid client", !s.requestAppointment(new Client("C3","","x"),"General",T,"online").success() && s.appointments().isEmpty());
        check("T06 wrong specialty", !s.requestAppointment(C,"Dental",T,"online").success());
        check("T07 walk-in", s.requestAppointment(C,"General",T,"walk-in").success());
        s = setup((d,m) -> false);
        r = s.requestAppointment(C,"General",T,"online");
        check("T08 failed delivery retains booking", r.success() && !r.notified && s.appointments().size()==1);
        s.records().put("C1","Sample summary");
        check("T09 authorised summary", s.records().getSummary("C1",true).isPresent());
        boolean denied=false;
        try { s.records().getSummary("C1",false); } catch(SecurityException ex) { denied=true; }
        check("T10 unauthorised denied",denied);
        check("T11 missing summary",s.records().getSummary("unknown",true).isEmpty());
        final AppointmentSystem shared=setup(new EmailChannel());
        ExecutorService pool=Executors.newFixedThreadPool(2);
        Future<BookingResult> a=pool.submit(()->shared.requestAppointment(C,"General",T,"online"));
        Future<BookingResult> b=pool.submit(()->shared.requestAppointment(new Client("C2","Other","b@example.test"),"General",T,"walk-in"));
        check("T12 concurrent booking", a.get().success()!=b.get().success() && shared.appointments().size()==1);
        pool.shutdown();
        System.out.println("Passed: " + passed);
    }
}
