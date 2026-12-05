import math

import numpy as np
import pandas as pd
from scipy import stats

RES = "res/"
ALPHA = 0.05
SERVICE = 8
GAPS = {1: 10, 2: 5}
MODELS = ("qs", "pn")


def erlang(c, lam, mu):
    a = lam / mu
    rho = a / c
    s = sum(a**k / math.factorial(k) for k in range(c))
    top = a**c / math.factorial(c) / (1 - rho)
    lq = top / (s + top) * rho / (1 - rho)
    return rho, lq, lq / lam + 1 / mu


def compare():
    d = pd.read_csv(RES + "mmc.csv")
    out = {}
    for c, gap in GAPS.items():
        theory = erlang(c, 1 / gap, 1 / SERVICE)
        for model in MODELS:
            g = d[(d.servers == c) & (d.model == model)]
            for name, expected, x in (
                ("rho", theory[0], g.rho),
                ("lq", theory[1], g.lq),
                ("w", theory[2], g.w),
            ):
                mean = x.mean()
                half = (
                    stats.t.ppf(1 - ALPHA / 2, len(x) - 1)
                    * x.std(ddof=1)
                    / np.sqrt(len(x))
                )
                key = "ver_%d_%s_%s" % (c, model, name)
                out[key + "_theory"] = expected
                out[key + "_mean"] = mean
                out[key + "_half"] = half
                out[key + "_in"] = float(abs(mean - expected) <= half)
    hits = [value for key, value in out.items() if key.endswith("_in")]
    out["ver_hits"] = sum(hits)
    out["ver_total"] = len(hits)
    return out
