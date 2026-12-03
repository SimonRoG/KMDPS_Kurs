public class Main {

    public static void main(String[] args) {
        run("base", Tv.BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        run("change 1", Tv.CHANGE1_BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        run("change 2", Tv.BATCH, Tv.TUNE_PROB, Tv.CHANGE2_TUNER_TO_PACK, false);
        run("change 3", Tv.BATCH, Tv.CHANGE3_TUNE_PROB, Tv.TUNER_TO_PACK, true);
    }

    static void run(String name, int batch, double p, double q, boolean useStage) {
        Tv.qs(name, batch, p, q, useStage);
        Tv.petri(name, batch, p, q, useStage);
    }
}
