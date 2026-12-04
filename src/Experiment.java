import java.io.*;
import java.util.*;
import sim.*;
import sim.Process;

public class Experiment {

    static final double TIME = Tv.TIME;
    static final double WARMUP = 100_000;
    static final int REPS = 30;
    static final double GAP_HALF = (Tv.GAP_MAX - Tv.GAP_MIN) / 2;
    static final double TUNE_HALF = (Tv.TUNE_MAX - Tv.TUNE_MIN) / 2;
    static final double BASE_GAP = (Tv.GAP_MAX + Tv.GAP_MIN) / 2;
    static final double BASE_TUNE = (Tv.TUNE_MAX + Tv.TUNE_MIN) / 2;
    static final double[] GAP_LEVELS = { 5.5, 7.0 };
    static final double[] PROB_LEVELS = { 0.10, 0.15 };
    static final double[] TUNE_LEVELS = { 25, 30 };

    static class Qs {

        Create create;
        Process stage;
        Process check;
        Process tune;
        Despose out;
        Model model;

        Qs(double gap, int batch, double p, double q, double tuneTime, boolean useStage) {
            Element.resetIds();
            ArrayList<Element> list = new ArrayList<>();
            create = new Create(0) {
                @Override
                public void outAct() {
                    super.outAct();
                    for (int i = 1; i < batch; i++) getNextElement().inAct();
                }
            };
            create.setDistribution("unif");
            create.setDelayMean(gap - GAP_HALF);
            create.setDelayDev(gap + GAP_HALF);
            list.add(create);
            if (useStage) {
                stage = new Process(Tv.STAGE_TIME);
                stage.setNumDevices(Tv.STAGE_DEVICES);
                list.add(stage);
            }
            check = new Process(0);
            check.setDistribution("unif");
            check.setDelayMean(Tv.CHECK_MIN);
            check.setDelayDev(Tv.CHECK_MAX);
            check.setNumDevices(Tv.CONTROLLERS);
            list.add(check);
            tune = new Process(0);
            tune.setDistribution("unif");
            tune.setDelayMean(tuneTime - TUNE_HALF);
            tune.setDelayDev(tuneTime + TUNE_HALF);
            list.add(tune);
            out = new Despose();
            list.add(out);
            create.setNextElement(useStage ? stage : check);
            if (useStage) stage.setNextElement(check);
            check.setNextElements(new Element[] { tune, out }, new double[] { p, 1 - p });
            tune.setNextElements(new Element[] { out, check }, new double[] { q, 1 - q });
            model = new Model(list);
        }

        void run(double t) {
            PrintStream console = System.out;
            System.setOut(new PrintStream(OutputStream.nullOutputStream()));
            model.simulate(t);
            System.setOut(console);
        }

        double[] snap() {
            double busyStage = stage == null ? 0 : stage.getMeanLoad();
            return new double[] { check.getMeanQueue(), check.getMeanLoad(), tune.getMeanQueue(), tune.getMeanLoad(), busyStage, out.getQuantity() };
        }

        int events() {
            return create.getQuantity() + check.getQuantity() + tune.getQuantity() + (stage == null ? 0 : stage.getQuantity());
        }
    }

    static Qs base() {
        return new Qs(BASE_GAP, Tv.BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, BASE_TUNE, false);
    }

    static double[] window(double[] a, double[] b, double dt) {
        double lqCheck = (b[0] - a[0]) / dt;
        double busyCheck = (b[1] - a[1]) / dt;
        double lqTune = (b[2] - a[2]) / dt;
        double busyTune = (b[3] - a[3]) / dt;
        double busyStage = (b[4] - a[4]) / dt;
        double throughput = (b[5] - a[5]) / dt;
        double inSystem = lqCheck + busyCheck + lqTune + busyTune + busyStage;
        return new double[] { inSystem / throughput, lqCheck, lqTune, busyCheck / Tv.CONTROLLERS, busyTune / Tv.TUNERS, throughput };
    }

    static double[] measure(Qs s) {
        s.run(WARMUP);
        double[] a = s.snap();
        s.run(TIME);
        return window(a, s.snap(), TIME - WARMUP);
    }

    static Map<String, Double> petri(int batch, double p, double q, boolean useStage) {
        PrintStream console = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buffer));
        Tv.petri(batch, p, q, useStage);
        System.setOut(console);
        Map<String, Double> m = new HashMap<>();
        String section = "";
        for (String line : buffer.toString().split("\n")) {
            if (line.endsWith(":")) section = line.substring(0, line.length() - 1);
            else if (line.contains(": ")) m.put(section + "|" + line.substring(0, line.indexOf(": ")), Double.parseDouble(line.substring(line.indexOf(": ") + 2).split(" ")[0]));
        }
        return m;
    }

    static String row(Object... v) {
        StringBuilder sb = new StringBuilder();
        for (Object x : v) {
            if (sb.length() > 0) sb.append(',');
            sb.append(x instanceof Double ? String.format(Locale.ROOT, "%.6f", x) : x);
        }
        return sb.toString();
    }

    static PrintWriter open(String name, String header) throws IOException {
        PrintWriter w = new PrintWriter("res/" + name);
        w.println(header);
        return w;
    }

    static void pilot() throws IOException {
        double window = 2_000;
        try (PrintWriter w = open("pilot.csv", "rep,t,w")) {
            for (int rep = 1; rep <= 100; rep++) {
                Qs s = base();
                double[] prev = s.snap();
                for (double t = window; t <= 400_000; t += window) {
                    s.run(t);
                    double[] cur = s.snap();
                    w.println(row(rep, t, window(prev, cur, window)[0]));
                    prev = cur;
                }
            }
        }
    }

    static void scenario(PrintWriter w, String name, int batch, double p, double q, boolean useStage) {
        for (int rep = 1; rep <= REPS; rep++) {
            double[] r = measure(new Qs(BASE_GAP, batch, p, q, BASE_TUNE, useStage));
            w.println(row(name, "qs", rep, r[0], r[1], r[2], r[3], r[4], r[5]));
            Map<String, Double> m = petri(batch, p, q, useStage);
            w.println(row(name, "pn", rep, m.get("sojourn time by little's law|mean sojourn time"), m.get("mean queue length|controllers"), m.get("mean queue length|tuner"), m.get("device load|controllers"), m.get("device load|tuner"), m.get("sojourn time by little's law|throughput")));
        }
    }

    static void scenarios() throws IOException {
        try (PrintWriter w = open("scenarios.csv", "scenario,model,rep,w,lq_check,lq_tune,rho_c,rho_t,throughput")) {
            scenario(w, "base", Tv.BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
            scenario(w, "1", Tv.CHANGE1_BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
            scenario(w, "2", Tv.BATCH, Tv.TUNE_PROB, Tv.CHANGE2_TUNER_TO_PACK, false);
            scenario(w, "3", Tv.BATCH, Tv.CHANGE3_TUNE_PROB, Tv.TUNER_TO_PACK, true);
        }
    }

    static void growth() throws IOException {
        try (PrintWriter w = open("growth.csv", "rep,t,queue")) {
            for (int rep = 1; rep <= 10; rep++) {
                Qs s = new Qs(BASE_GAP, Tv.CHANGE1_BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, BASE_TUNE, false);
                for (double t = 200; t <= 20_000; t += 200) {
                    s.run(t);
                    w.println(row(rep, t, s.check.getQueue()));
                }
            }
        }
    }

    static void factorial() throws IOException {
        try (PrintWriter w = open("factorial.csv", "point,rep,x1,x2,x3,gap,p,tune,w,lq_check,lq_tune,rho_c,rho_t")) {
            int point = 0;
            for (int i3 = 0; i3 < 2; i3++) {
                for (int i2 = 0; i2 < 2; i2++) {
                    for (int i1 = 0; i1 < 2; i1++) {
                        point++;
                        for (int rep = 1; rep <= REPS; rep++) {
                            double[] r = measure(new Qs(GAP_LEVELS[i1], Tv.BATCH, PROB_LEVELS[i2], Tv.TUNER_TO_PACK, TUNE_LEVELS[i3], false));
                            w.println(row(point, rep, 2 * i1 - 1, 2 * i2 - 1, 2 * i3 - 1, GAP_LEVELS[i1], PROB_LEVELS[i2], TUNE_LEVELS[i3], r[0], r[1], r[2], r[3], r[4]));
                        }
                    }
                }
            }
        }
    }

    static void complexity() throws IOException {
        base().run(TIME);
        try (PrintWriter w = open("complexity.csv", "t,rep,ms,events")) {
            for (double t : new double[] { 100_000, 200_000, 400_000, 1_000_000 }) {
                for (int rep = 1; rep <= 10; rep++) {
                    long start = System.nanoTime();
                    Qs s = base();
                    s.run(t);
                    w.println(row(t, rep, (System.nanoTime() - start) / 1e6, s.events()));
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        System.out.println("pilot (1/5)");
        pilot();
        System.out.println("scenarios (2/5)");
        scenarios();
        System.out.println("growth (3/5)");
        growth();
        System.out.println("factorial (4/5)");
        factorial();
        System.out.println("complexity (5/5)");
        complexity();
    }
}
