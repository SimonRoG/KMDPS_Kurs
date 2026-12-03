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

    static void qs(String name, int batch, double p, double q, boolean useStage) {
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

        System.out.println("qs " + name + " created = " + create.getQuantity() * batch + ", done = " + out.getQuantity());
    }

    static void petri(String name, int batch, double p, double q, boolean useStage) {
        Place[] places = { new Place("source", SOURCE_MARKING), new Place("wait_ctrl", 0), new Place("ctrl_free", CONTROLLERS), new Place("checked", 0), new Place("wait_tune", 0), new Place("tuner_free", TUNERS), new Place("packed", 0), new Place("buffer", 0) };

        int[] generateOut = new int[batch + 1];
        Arrays.fill(generateOut, useStage ? BUFFER : WAIT_CHECK);
        generateOut[0] = SOURCE;
        int tuneOut = q > 0 ? BUFFER : WAIT_CHECK;

        ArrayList<Transition> list = new ArrayList<>();
        list.add(uniform("generate", GAP_MIN, GAP_MAX, new int[] { SOURCE }, generateOut));
        list.add(uniform("check", CHECK_MIN, CHECK_MAX, new int[] { WAIT_CHECK, CHECK_FREE }, new int[] { CHECKED, CHECK_FREE }));
        list.add(fixed("accept", INSTANT, 1 - p, new int[] { CHECKED }, new int[] { PACKED }));
        list.add(fixed("reject", INSTANT, p, new int[] { CHECKED }, new int[] { WAIT_TUNE }));
        list.add(uniform("tune", TUNE_MIN, TUNE_MAX, new int[] { WAIT_TUNE, TUNER_FREE }, new int[] { tuneOut, TUNER_FREE }));
        if (useStage) {
            list.add(fixed("stage", STAGE_TIME, CERTAIN, new int[] { BUFFER }, new int[] { WAIT_CHECK }));
        }
        if (q > 0) {
            list.add(fixed("pack", INSTANT, q, new int[] { BUFFER }, new int[] { PACKED }));
            list.add(fixed("back", INSTANT, 1 - q, new int[] { BUFFER }, new int[] { WAIT_CHECK }));
        }

        new PetriSim(places, list.toArray(new Transition[0])).go(TIME);

        System.out.println("petri " + name + " done = " + places[PACKED].mark);
    }

    static Transition uniform(String name, double min, double max, int[] in, int[] out) {
        return new Transition(name, (min + max) / 2, Transition.Dist.UNI, (max - min) / 2, PRIORITY, UNLIMITED, in, out);
    }

    static Transition fixed(String name, double time, double prob, int[] in, int[] out) {
        return new Transition(name, time, Transition.Dist.DET, NO_SPREAD, PRIORITY, prob, UNLIMITED, in, out);
    }
}
