import java.util.List;
import java.time.LocalDateTime;

public class VisitTests {
    static void test(String id, boolean ok) {
        if (!ok) throw new AssertionError(id);
        System.out.println("PASS " + id);
    }

    public static void main(String[] args) {
        LocalDateTime t = LocalDateTime.of(2030,1,10,10,0);
        var later = t.plusHours(1);
        var c = new Client("C1","Sam","s@example.test");
        var p = new Practitioner("P1","General");
        var s = new AppointmentSystem((d,m) -> {
            throw new IllegalStateException("offline");
        });
        s.addSlot(p, t);
        s.addSlot(p, later);
        Visit v = new Visit(s);
        var r = v.submit(c,"General","online",List.of(t.minusHours(1),t));
        var a = r.appointment;
        test("V01 fallback", a.time.equals(t) && a.practitioner == p
                && a.client == c && a.course.client == c
                && s.appointments().equals(List.of(a)));
        test("V02 pending", !r.notified && v.followUp().contains(a.id));
        boolean denied = false;
        try { v.history(a.id,false); }
        catch (SecurityException ex) { denied = true; }
        test("V03 denied", denied && v.toReview().contains(a.id));
        test("V04 missing", v.history(a.id,true).isEmpty()
                && v.toReview().contains(a.id));
        s.records().put(c.id,"Sample history");
        test("V05 retrieved", v.history(a.id,true).orElseThrow()
                .equals("Sample history") && v.toReview().isEmpty());
        var copy = new Client("C1","Sam","s@example.test");
        var dup = v.submit(copy,"General","walk-in",List.of(t,later));
        test("V06 duplicate", dup.message.equals("Duplicate request")
                && s.appointments().equals(List.of(a)));
        var b = v.submit(copy,"General","walk-in",List.of(later));
        test("V07 reuse", b.appointment.client == c
                && s.appointments().size() == 2);
        var other = new Client("C1","Other","o@example.test");
        test("V08 conflict", v.submit(other,"General","online",List.of(t))
                .message.equals("Verify identity"));
        test("V09 invalid route", !v.submit(c,"General","phone",List.of(t))
                .success() && s.appointments().size() == 2);
        test("V10 unavailable", v.submit(c,"General","online",
                List.of(t.plusDays(1))).message.equals("No slot")
                && s.appointments().equals(List.of(a,b.appointment)));
    }
}
