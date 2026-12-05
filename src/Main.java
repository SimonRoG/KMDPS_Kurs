import java.io.*;

public class Main {

    public static void main(String[] args) throws IOException {
        System.setOut(new PrintStream("res/main.txt"));
        run("base", Tv.BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        run("change 1", Tv.CHANGE1_BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        run("change 2", Tv.BATCH, Tv.TUNE_PROB, Tv.CHANGE2_TUNER_TO_PACK, false);
        run("change 3", Tv.BATCH, Tv.CHANGE3_TUNE_PROB, Tv.TUNER_TO_PACK, true);
    }

    static void run(String name, int batch, double p, double q, boolean useStage) {
        System.out.printf("%s, time: %.0f min%n%n", name, Tv.TIME);
        Tv.qs(batch, p, q, useStage);
        Tv.petri(batch, p, q, useStage);
    }
}
