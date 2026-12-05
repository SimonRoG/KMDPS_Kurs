import java.io.*;
import java.util.*;
import petri.*;
import sim.*;
import sim.Process;

public class Verify {

    static final double TIME = 1_000_000;
    static final int REPS = 30;
    static final double SERVICE = 8;
    static final int UNLIMITED = Integer.MAX_VALUE;
    static final double[][] CASES = {
        { 1, 10 },
        { 2, 5 },
    };

    static double[] qs(int c, double gap) {
        Element.resetIds();
        Create create = new Create(0);
        create.setDistribution("exp");
        create.setDelayMean(gap);
        Process server = new Process(0);
        server.setDistribution("exp");
        server.setDelayMean(SERVICE);
        server.setNumDevices(c);
        Despose out = new Despose();
        create.setNextElement(server);
        server.setNextElement(out);
        PrintStream console = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        new Model(new ArrayList<>(List.of(create, server, out))).simulate(TIME);
        System.setOut(console);
        double busy = server.getMeanLoad() / TIME;
        double queue = server.getMeanQueue() / TIME;
        return new double[] { busy / c, queue, (busy + queue) / (out.getQuantity() / TIME) };
    }

    static double[] petri(int c, double gap) {
        Place[] places = { new Place("source", 1), new Place("queue", 0), new Place("free", c), new Place("done", 0) };
        Transition arrive = new Transition("arrive", gap, Transition.Dist.EXP, 0, 1, UNLIMITED, new int[] { 0 }, new int[] { 0, 1 });
        Transition serve = new Transition("serve", SERVICE, Transition.Dist.EXP, 0, 1, UNLIMITED, new int[] { 1, 2 }, new int[] { 3, 2 });
        new PetriSim(places, new Transition[] { arrive, serve }).go(TIME);
        double busy = serve.getMean(TIME);
        double queue = places[1].getMean(TIME);
        return new double[] { busy / c, queue, (busy + queue) / (places[3].mark / TIME) };
    }

    public static void main(String[] args) throws IOException {
        try (PrintWriter w = new PrintWriter("res/mmc.csv")) {
            w.println("model,servers,rep,rho,lq,w");
            for (double[] k : CASES) {
                for (int rep = 1; rep <= REPS; rep++) {
                    double[] a = qs((int) k[0], k[1]);
                    w.printf(Locale.ROOT, "qs,%d,%d,%.6f,%.6f,%.6f%n", (int) k[0], rep, a[0], a[1], a[2]);
                    double[] b = petri((int) k[0], k[1]);
                    w.printf(Locale.ROOT, "pn,%d,%d,%.6f,%.6f,%.6f%n", (int) k[0], rep, b[0], b[1], b[2]);
                }
            }
        }
    }
}
