import re

SOURCE = (
    open("src/Tv.java", encoding="utf-8").read()
    + open("src/Experiment.java", encoding="utf-8").read()
)


def const(name):
    return float(
        re.search(r"static final \w+ %s = ([^;]+);" % name, SOURCE)
        .group(1)
        .replace("_", "")
    )


GAP = (const("GAP_MIN") + const("GAP_MAX")) / 2
CHECK = (const("CHECK_MIN") + const("CHECK_MAX")) / 2
TUNE = (const("TUNE_MIN") + const("TUNE_MAX")) / 2
CONTROLLERS = int(const("CONTROLLERS"))
TUNERS = int(const("TUNERS"))
STAGE_TIME = const("STAGE_TIME")
STAGE_DEVICES = int(const("STAGE_DEVICES"))
TIME = const("TIME")
WARMUP = const("WARMUP")

SCENARIOS = {
    "base": dict(
        k=int(const("BATCH")), p=const("TUNE_PROB"), q=const("TUNER_TO_PACK")
    ),
    "1": dict(
        k=int(const("CHANGE1_BATCH")),
        p=const("TUNE_PROB"),
        q=const("TUNER_TO_PACK"),
    ),
    "2": dict(
        k=int(const("BATCH")),
        p=const("TUNE_PROB"),
        q=const("CHANGE2_TUNER_TO_PACK"),
    ),
    "3": dict(
        k=int(const("BATCH")),
        p=const("CHANGE3_TUNE_PROB"),
        q=const("TUNER_TO_PACK"),
        stage=True,
    ),
}


def theory(p, q, k=1, gap=GAP, tune=TUNE, stage=False):
    checks = 1 / (1 - p * (1 - q))
    lam0 = k / gap
    bound_c = CONTROLLERS / (checks * CHECK)
    bound_t = TUNERS / (checks * p * tune)
    lam = min(lam0, bound_c, bound_t)
    return {
        "K": checks,
        "lam0": lam0,
        "bound": min(bound_c, bound_t),
        "lam": lam,
        "rho_c": lam * checks * CHECK / CONTROLLERS,
        "rho_t": lam * checks * p * tune / TUNERS,
        "rho_s": lam * STAGE_TIME / STAGE_DEVICES if stage else 0.0,
        "service": checks * CHECK + checks * p * tune,
    }
