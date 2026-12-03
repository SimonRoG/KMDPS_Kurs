import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import sim.*;
import sim.Process;

public class Main {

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

    public static void main(String[] args) {
        qs("base", BATCH, TUNE_PROB, TUNER_TO_PACK, false);
        qs("change 1", CHANGE1_BATCH, TUNE_PROB, TUNER_TO_PACK, false);
        qs("change 2", BATCH, TUNE_PROB, CHANGE2_TUNER_TO_PACK, false);
        qs("change 3", BATCH, CHANGE3_TUNE_PROB, TUNER_TO_PACK, true);
    }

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
}
