import java.io.*;
import java.util.*;
import petri.*;
import sim.*;
import sim.Process;

public class Tv {

    static final double TIME = 1_000_000;
    static final double GAP_MIN = 3.5;
    static final double GAP_MAX = 7.5;
    static final double CHECK_MIN = 6;
    static final double CHECK_MAX = 12;
    static final int CONTROLLERS = 2;
    static final double TUNE_MIN = 20;
    static final double TUNE_MAX = 40;
    static final int BATCH = 1;
    static final double TUNE_PROB = 0.15;
    static final double TUNER_TO_PACK = 0;
    static final int CHANGE1_BATCH = 2;
    static final double CHANGE2_TUNER_TO_PACK = 0.4;
    static final double CHANGE3_TUNE_PROB = 0.05;
    static final double STAGE_TIME = 5;
    static final int STAGE_DEVICES = 10;
    static final int TUNERS = 1;
    static final int SOURCE_MARKING = 1;
    static final int PRIORITY = 1;
    static final int UNLIMITED = Integer.MAX_VALUE;
    static final double INSTANT = 0;
    static final double NO_SPREAD = 0;
    static final double CERTAIN = 1;
    static final int SOURCE = 0;
    static final int WAIT_CHECK = 1;
    static final int CHECK_FREE = 2;
    static final int CHECKED = 3;
    static final int WAIT_TUNE = 4;
    static final int TUNER_FREE = 5;
    static final int PACKED = 6;
    static final int BUFFER = 7;

    static void qs(int batch, double p, double q, boolean useStage) {
        Element.resetIds();
        ArrayList<Element> list = new ArrayList<>();

        Create create = new Create(0) {
            @Override
            public void outAct() {
                super.outAct();
                for (int i = 1; i < batch; i++) getNextElement().inAct();
            }
        };
        create.setDistribution("unif");
        create.setDelayMean(GAP_MIN);
        create.setDelayDev(GAP_MAX);
        list.add(create);

        Process stage = null;
        if (useStage) {
            stage = new Process(STAGE_TIME);
            stage.setNumDevices(STAGE_DEVICES);
            list.add(stage);
        }

        Process check = new Process(0);
        check.setDistribution("unif");
        check.setDelayMean(CHECK_MIN);
        check.setDelayDev(CHECK_MAX);
        check.setNumDevices(CONTROLLERS);
        list.add(check);

        Process tune = new Process(0);
        tune.setDistribution("unif");
        tune.setDelayMean(TUNE_MIN);
        tune.setDelayDev(TUNE_MAX);
        list.add(tune);

        Despose out = new Despose();
        list.add(out);

        if (useStage) {
            create.setNextElement(stage);
            stage.setNextElement(check);
        } else {
            create.setNextElement(check);
        }
        check.setNextElements(new Element[] { tune, out }, new double[] { p, 1 - p });
        tune.setNextElements(new Element[] { out, check }, new double[] { q, 1 - q });

        PrintStream console = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        new Model(list).simulate(TIME);
        System.setOut(console);

        int done = out.getQuantity();
        System.out.println("queueing system:");
        System.out.println("arrived: " + create.getQuantity() * batch + " tv");
        System.out.println("processed: " + done + " tv");
        System.out.println("checks: " + check.getQuantity());
        System.out.printf("checks per tv: %.4f%n", (double) check.getQuantity() / done);
        System.out.println("tunings: " + tune.getQuantity());
        System.out.printf("tunings per check: %.4f%n", (double) tune.getQuantity() / check.getQuantity());
        double busyStage = useStage ? stage.getMeanLoad() / TIME : 0;
        print(done, check.getMeanLoad() / TIME, tune.getMeanLoad() / TIME, busyStage, check.getMeanQueue() / TIME, tune.getMeanQueue() / TIME, useStage);
    }

    static void petri(int batch, double p, double q, boolean useStage) {
        // prettier-ignore
        Place[] places = {
            new Place("source", SOURCE_MARKING),
            new Place("wait_ctrl", 0),
            new Place("ctrl_free", CONTROLLERS),
            new Place("checked", 0),
            new Place("wait_tune", 0),
            new Place("tuner_free", TUNERS),
            new Place("packed", 0),
            new Place("buffer", 0)
        };

        int[] generateOut = new int[batch + 1];
        Arrays.fill(generateOut, useStage ? BUFFER : WAIT_CHECK);
        generateOut[0] = SOURCE;
        int tuneOut = q > 0 ? BUFFER : WAIT_CHECK;

        Transition check = uniform("check", CHECK_MIN, CHECK_MAX, new int[] { WAIT_CHECK, CHECK_FREE }, new int[] { CHECKED, CHECK_FREE });
        Transition tune = uniform("tune", TUNE_MIN, TUNE_MAX, new int[] { WAIT_TUNE, TUNER_FREE }, new int[] { tuneOut, TUNER_FREE });
        Transition stage = fixed("stage", STAGE_TIME, CERTAIN, new int[] { BUFFER }, new int[] { WAIT_CHECK });

        ArrayList<Transition> list = new ArrayList<>();
        list.add(uniform("generate", GAP_MIN, GAP_MAX, new int[] { SOURCE }, generateOut));
        list.add(check);
        list.add(fixed("accept", INSTANT, 1 - p, new int[] { CHECKED }, new int[] { PACKED }));
        list.add(fixed("reject", INSTANT, p, new int[] { CHECKED }, new int[] { WAIT_TUNE }));
        list.add(tune);
        if (useStage) {
            list.add(stage);
        }
        if (q > 0) {
            list.add(fixed("pack", INSTANT, q, new int[] { BUFFER }, new int[] { PACKED }));
            list.add(fixed("back", INSTANT, 1 - q, new int[] { BUFFER }, new int[] { WAIT_CHECK }));
        }

        new PetriSim(places, list.toArray(new Transition[0])).go(TIME);

        int done = places[PACKED].mark;
        System.out.println("stochastic petri net:");
        System.out.println("processed: " + done + " tv");
        print(done, check.getMean(TIME), tune.getMean(TIME), stage.getMean(TIME), places[WAIT_CHECK].getMean(TIME), places[WAIT_TUNE].getMean(TIME), useStage);
    }

    static void print(int done, double busyCheck, double busyTune, double busyStage, double queueCheck, double queueTune, boolean useStage) {
        System.out.println();
        System.out.println("device load:");
        System.out.printf("controllers: %.4f%n", busyCheck / CONTROLLERS);
        System.out.printf("tuner: %.4f%n", busyTune / TUNERS);
        if (useStage) {
            System.out.printf("extra stage: %.4f%n", busyStage / STAGE_DEVICES);
        }
        System.out.printf("mean busy devices: %.4f%n", busyCheck + busyTune + busyStage);
        System.out.println();
        System.out.println("mean queue length:");
        System.out.printf("controllers: %.4f%n", queueCheck);
        System.out.printf("tuner: %.4f%n", queueTune);
        double inSystem = busyCheck + busyTune + busyStage + queueCheck + queueTune;
        double throughput = done / TIME;
        System.out.println();
        System.out.println("sojourn time by little's law:");
        System.out.printf("mean in system: %.4f tv%n", inSystem);
        System.out.printf("throughput: %.4f tv/min%n", throughput);
        System.out.printf("mean sojourn time: %.4f min%n", inSystem / throughput);
        System.out.println();
    }

    static Transition uniform(String name, double min, double max, int[] in, int[] out) {
        return new Transition(name, (min + max) / 2, Transition.Dist.UNI, (max - min) / 2, PRIORITY, UNLIMITED, in, out);
    }

    static Transition fixed(String name, double time, double prob, int[] in, int[] out) {
        return new Transition(name, time, Transition.Dist.DET, NO_SPREAD, PRIORITY, prob, UNLIMITED, in, out);
    }
}
