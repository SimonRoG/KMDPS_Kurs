import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import sim.*;

public class Main {

    static final double TIME = 1_000_000;
    static final double GAP_MIN = 3.5;
    static final double GAP_MAX = 7.5;
    static final double CHECK_MIN = 6;
    static final double CHECK_MAX = 12;
    static final int CONTROLLERS = 2;
    static final double TUNE_MIN = 20;
    static final double TUNE_MAX = 40;
    static final double TUNE_PROB = 0.15;
    static final double TUNER_TO_PACK = 0;

    public static void main(String[] args) {
        qs(TUNE_PROB, TUNER_TO_PACK);
    }

    static void qs(double p, double q) {
        Element.resetIds();

        Create create = new Create(0);
        create.setDistribution("unif");
        create.setDelayMean(GAP_MIN);
        create.setDelayDev(GAP_MAX);

        Process check = new Process(0);
        check.setDistribution("unif");
        check.setDelayMean(CHECK_MIN);
        check.setDelayDev(CHECK_MAX);
        check.setNumDevices(CONTROLLERS);

        Process tune = new Process(0);
        tune.setDistribution("unif");
        tune.setDelayMean(TUNE_MIN);
        tune.setDelayDev(TUNE_MAX);

        Despose out = new Despose();

        create.setNextElement(check);
        check.setNextElements(new Element[] { tune, out }, new double[] { p, 1 - p });
        tune.setNextElements(new Element[] { out, check }, new double[] { q, 1 - q });

        ArrayList<Element> list = new ArrayList<>();
        list.add(create);
        list.add(check);
        list.add(tune);
        list.add(out);

        PrintStream console = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        new Model(list).simulate(TIME);
        System.setOut(console);

        System.out.println("qms created = " + create.getQuantity() + ", done = " + out.getQuantity());
    }
}
