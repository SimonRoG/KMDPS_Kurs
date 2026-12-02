package petri;

import java.util.ArrayList;
import java.util.List;

public class Transition {
    public enum Dist { EXP, DET, NRM, UNI }

    public final String name;
    public final int priority;
    public final double prob;
    protected final double delay;
    protected final double std;
    protected final Dist dist;
    protected final int maxChannels;
    public final int[] inP;
    public final int[] outP;
    protected final List<Double> timeOuts = new ArrayList<>();
    private double acc;

    public Transition(String name, double delay, Dist dist, double std,
                      int priority, double prob, int maxChannels, int[] inP, int[] outP) {
        this.name = name; this.delay = delay; this.dist = dist; this.std = std;
        this.priority = priority; this.prob = prob;
        this.maxChannels = maxChannels; this.inP = inP; this.outP = outP;
    }

    public Transition(String name, double delay, Dist dist, double std,
                      int priority, int maxChannels, int[] inP, int[] outP) {
        this(name, delay, dist, std, priority, 1.0, maxChannels, inP, outP);
    }

    // task1 backward-compatible constructor
    public Transition(String name, double delay, boolean isExp,
                      int priority, int maxChannels, int[] inP, int[] outP) {
        this(name, delay, isExp ? Dist.EXP : Dist.DET, 0, priority, 1.0, maxChannels, inP, outP);
    }

    public int buffer() { return timeOuts.size(); }

    public double minTime() { return timeOuts.isEmpty() ? Double.MAX_VALUE : timeOuts.get(0); }

    public boolean condition(Place[] places) {
        if (buffer() >= maxChannels) return false;
        for (int i : inP) if (places[i].mark < 1) return false;
        return true;
    }

    public void actIn(Place[] places, double t) {
        for (int i : inP) places[i].mark--;
        double tOut = t + sample();
        int idx = 0;
        while (idx < timeOuts.size() && timeOuts.get(idx) <= tOut) idx++;
        timeOuts.add(idx, tOut);
    }

    public void actOut(Place[] places) {
        timeOuts.remove(0);
        for (int i : outP) places[i].mark++;
    }

    private double sample() {
        switch (dist) {
            case EXP: return -delay * Math.log(Math.random());
            case DET: return delay;
            case NRM: return Math.max(0, delay + std * gaussian());
            case UNI: return delay - std + 2 * std * Math.random();
            default:  return delay;
        }
    }

    private static double gaussian() {
        double u;
        do { u = Math.random(); } while (u == 0);
        return Math.sqrt(-2 * Math.log(u)) * Math.cos(2 * Math.PI * Math.random());
    }

    public void doStatistics(double dt) { acc += buffer() * dt; }

    public double getMean(double timeMod) { return acc / timeMod; }
}
