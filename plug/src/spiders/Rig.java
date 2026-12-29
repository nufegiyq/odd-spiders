package spiders;
import java.util.*;
import org.joml.*;
import java.lang.Math;

/** Works out where each piece of one creature goes. Angles are written the way the model was drawn (front is -z, right is +x) and turned round once. The same formulas are in bedrock.py; check/same.py compares the two. */
public class Rig {
    public record Bone(String name, String parent, Vector3f pivot, String item) {}
    public record Pose(Vector3f pos, Quaternionf rot) {}
    /** step: how far through one stride, 0 to 1. go: how much he is walking, 0 to 1. fx, fy, fz: how far each foot is from where it rests, in sixteenths of a block (right legs first; ahead is minus). climb, air, bite, dead: 0 to 1. ground: how much higher the ground is under each foot (right legs first). */
    public record State(double t, double step, double go, double[] fx, double[] fy, double[] fz, double bodyYaw, double headYaw, double headPitch, double climb, double air, double bite, double dead, double[] ground) {}
    /** How much of a stride a foot spends on the ground. */
    public static final double DOWN = .56;
    private record Leg(double hx, double hy, double hz, double fx, double fz) {}
    public final String name; public final List<Bone> bones = new ArrayList<>(); private final Map<String, Bone> by = new HashMap<>(); private final List<Leg> legs = new ArrayList<>(); private final Map<String, Double> num = new HashMap<>();
    private Rig(String name) { this.name = name; }
    public double n(String k) { return num.get(k); }
    public int legs() { return legs.size() * 2; }
    /** Where a foot rests, seen from the creature: {to its right, behind it}. */
    public double[] foot(int i) { Leg l = legs.get(i % legs.size()); return new double[]{i < legs.size() ? l.fx : -l.fx, l.fz}; }

    public static Map<String, Rig> read(List<String> lines) {
        Map<String, Rig> out = new LinkedHashMap<>(); Rig r = null;
        for (String s : lines) {
            String[] a = s.trim().split(" ");
            switch (a[0]) {
                case "look" -> { r = new Rig(a[1]); out.put(a[1], r); for (int i = 2; i < a.length; i++) { String[] kv = a[i].split("="); r.num.put(kv[0], Double.parseDouble(kv[1])); } }
                case "leg" -> r.legs.add(new Leg(Double.parseDouble(a[2]), Double.parseDouble(a[3]), Double.parseDouble(a[4]), Double.parseDouble(a[5]), Double.parseDouble(a[6])));
                case "bone" -> { Bone b = new Bone(a[1], a[2], new Vector3f(Float.parseFloat(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5])), a[6].equals("-") ? null : a[6]); r.bones.add(b); r.by.put(b.name, b); }
                default -> {}
            }
        }
        return out;
    }
    private static double sin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double cos(double d) { return Math.cos(Math.toRadians(d)); }
    private static double[] v(double... q) { return Arrays.copyOf(q, 6); }
    private static double mod(double a) { return a - Math.floor(a); }

    public Map<String, Pose> pose(State s) {
        Map<String, Pose> out = new LinkedHashMap<>();
        for (Bone b : bones) {
            double[] a = angles(b.name, s);
            // turn round to face +z: x and z change sign, angles about them too
            Quaternionf q = new Quaternionf().rotationZYX((float) -Math.toRadians(a[2]), (float) Math.toRadians(a[1]), (float) -Math.toRadians(a[0]));
            Vector3f off = new Vector3f(b.pivot); Pose p = out.get(b.parent);
            if (p != null) off.sub(by.get(b.parent).pivot);
            off.add((float) a[3], (float) a[4], (float) a[5]).mul(-1 / 16f, 1 / 16f, -1 / 16f);
            out.put(b.name, p == null ? new Pose(off, q) : new Pose(p.rot.transform(off).add(p.pos), new Quaternionf(p.rot).mul(q)));
        }
        return out;
    }
    /** Where a leg is in its own stride. Under DOWN it is on the ground. */
    public double phase(double step, int i) { int n = legs.size(), k = i % n; return mod(step + ((k + (i < n ? 1 : 0)) % 2) * .5 + .03 * k); }
    /** An even walk straight ahead, for the drawings and for comparing with Bedrock, which always walks like this. sz: half a stride. */
    public State even(double t, double step, double sz, double bodyYaw, double headYaw, double headPitch, double climb, double air, double bite, double dead) {
        double m = Math.min(1, Math.abs(sz) / 4); double[] x = new double[8], y = new double[8], z = new double[8];
        for (int i = 0; i < legs(); i++) { double q = phase(step, i), u; if (q < DOWN) u = 1 - 2 * q / DOWN; else { double k = (q - DOWN) / (1 - DOWN); u = -cos(k * 180); y[i] = n("lift") * m * sin(k * 180); } z[i] = u * sz; }
        return new State(t, step, m, x, y, z, bodyYaw, headYaw, headPitch, climb, air, bite, dead, new double[8]);
    }
    private static double bob(State s) { return .35 * s.go * cos(s.step * 720); }
    private double tip(State s) { return n("bite") * s.bite + 9 * s.air + .8 * sin(s.t * 70); }
    private double roll(State s) { double m = s.go; return 1.3 * m * sin(s.step * 360) + n("sway") * (1 - m) * sin(s.t * 55); }
    /** Each foot is put somewhere, then the turn, tilt and bend of the leg are worked out from that, so a foot on the ground stays there. Gives turn, tilt, half the bend, and how far the hip has moved. */
    private double[] leg(State s, int i, boolean left) {
        Leg l = legs.get(i); int n = legs.size(); int j = i + (left ? n : 0); double sg = left ? -1 : 1;
        boolean front = i * 2 < n; double x = sg * l.fx + s.fx[j], z = l.fz + s.fz[j], y = s.fy[j] + s.ground[j];
        y += s.air * (front ? 7 : 2); z += s.air * (front ? -4 : 4); if (i == 0 && n > 2) { y += 7 * s.bite; z -= 5 * s.bite; }
        double curl = s.dead * .55; x *= 1 - curl; z *= 1 - curl; y += s.dead * 3;
        double hy = bob(s) - l.hz * sin(tip(s)) + sg * l.hx * sin(roll(s)), hz = -n("lunge") * s.bite, dx = x - sg * l.hx, dy = l.hy + hy - y, dz = z - l.hz - hz, r = Math.hypot(dx, dz);
        return new double[]{Math.toDegrees(Math.atan2(-dx, -dz)), Math.toDegrees(Math.atan2(r, dy)), Math.toDegrees(Math.acos(Math.min(.998, Math.hypot(r, dy) / n("leg")))), hy, hz};
    }
    double[] angles(String b, State s) {
        if (b.startsWith("thigh") || b.startsWith("shin")) { double[] l = leg(s, b.charAt(b.length() - 1) - '0', b.charAt(b.length() - 2) == 'l'); return b.startsWith("shin") ? v(-2 * l[2]) : v(l[1] + l[2], l[0], 0, 0, l[3], l[4]); }
        double a = s.bite;
        return switch (b) {
            case "root" -> { double c = s.climb, z = -11.2 * c + 9 * sin(180 * c), y = -s.bodyYaw; yield v(90 * c, y, 180 * s.dead, z * sin(y), 13 * c + n("top") * s.dead, z * cos(y)); }          // on a wall the belly faces the wall, 0.7 of a block ahead; he leans back while tilting so his front legs clear it
            case "body" -> v(n("pitch") * (1 - s.dead) * (1 - .75 * s.climb) + tip(s), 0, roll(s), 0, bob(s), -n("lunge") * a);
            case "neck" -> v(-n("pitch") * (1 - s.dead) * (1 - .75 * s.climb));
            case "head" -> v(n("head") - s.headPitch * .7 - tip(s), -s.headYaw, 0);
            case "abd" -> v(n("abd") * (1 - s.dead) + 1.4 * sin(s.t * 90) - 5 * s.air);
            case "arm_r", "arm_l" -> v(42 * a + 1.5 * sin(s.t * 80));
            case "fore_r", "fore_l" -> v(-62 * a);
            case "claw_r", "claw_l" -> v(78 * a);
            default -> v();
        };
    }
}
