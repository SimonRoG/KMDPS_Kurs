package petri;

import java.util.ArrayList;
import java.util.List;

public class PetriSim {
    private final Place[] places;
    private final Transition[] transitions;
    private double t = 0;

    public PetriSim(Place[] places, Transition[] transitions) {
        this.places = places;
        this.transitions = transitions;
    }

    public void go(double timeMod) {
        t = 0;
        input();
        while (t < timeMod) {
            double tNext = Double.MAX_VALUE;
            for (Transition tr : transitions) tNext = Math.min(tNext, tr.minTime());
            if (tNext >= Double.MAX_VALUE / 2) break;

            double dt = tNext - t;
            for (Place p : places) p.doStatistics(dt);
            for (Transition tr : transitions) tr.doStatistics(dt);
            t = tNext;

            if (t < timeMod) {
                output();
                input();
            }
        }
    }

    private void output() {
        for (Transition tr : transitions)
            while (tr.buffer() > 0 && tr.minTime() == t) tr.actOut(places);
    }

    private void input() {
        List<Transition> candidates = findActive();
        while (!candidates.isEmpty()) {
            candidates.sort((a, b) -> b.priority - a.priority);
            Transition chosen = resolveConflict(candidates);
            chosen.actIn(places, t);
            candidates = findActive();
        }
    }

    private List<Transition> findActive() {
        List<Transition> list = new ArrayList<>();
        for (Transition tr : transitions) if (tr.condition(places)) list.add(tr);
        return list;
    }

    private Transition resolveConflict(List<Transition> candidates) {
        int maxPri = candidates.get(0).priority;
        List<Transition> top = new ArrayList<>();
        for (Transition tr : candidates) if (tr.priority == maxPri) top.add(tr);
        if (top.size() == 1) return top.get(0);
        double total = 0;
        for (Transition tr : top) total += tr.prob;
        double r = Math.random() * total;
        double cum = 0;
        for (Transition tr : top) {
            cum += tr.prob;
            if (r <= cum) return tr;
        }
        return top.get(top.size() - 1);
    }
}
