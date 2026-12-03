public class Main {

    public static void main(String[] args) {
        Tv.qs("base", Tv.BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        Tv.qs("change 1", Tv.CHANGE1_BATCH, Tv.TUNE_PROB, Tv.TUNER_TO_PACK, false);
        Tv.qs("change 2", Tv.BATCH, Tv.TUNE_PROB, Tv.CHANGE2_TUNER_TO_PACK, false);
        Tv.qs("change 3", Tv.BATCH, Tv.CHANGE3_TUNE_PROB, Tv.TUNER_TO_PACK, true);
    }
}
