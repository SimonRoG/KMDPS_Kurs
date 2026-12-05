import csv
import math
import re

import numpy as np
import pandas as pd
import theory
import verify
from scipy import stats

RES = "res/"
ALPHA = 0.05
WINDOW = 10
EPSILON = 10
SCENARIOS = ["base", "1", "2", "3"]
COLUMNS = ["rho_c", "rho_t", "lq_check", "lq_tune", "w", "throughput"]
TERMS = ["b0", "b1", "b2", "b3", "b12", "b13", "b23", "b123"]
BASE = 6

V = {}
LOG = []
SCEN = pd.read_csv(RES + "scenarios.csv")


def runs(model, scenario, column):
    return SCEN[(SCEN.model == model) & (SCEN.scenario == scenario)][column]


def ci(x):
    x = np.asarray(x, dtype=float)
    half = stats.t.ppf(1 - ALPHA / 2, len(x) - 1) * x.std(ddof=1) / np.sqrt(len(x))
    return x.mean(), half


def pilot():
    d = pd.read_csv(RES + "pilot.csv")
    y = d.groupby("t")["w"].mean()
    t, y = y.index.to_numpy(), y.to_numpy()
    smooth = np.empty_like(y)
    for k in range(len(y)):
        h = min(k, WINDOW, len(y) - 1 - k)
        smooth[k] = y[k - h : k + h + 1].mean()
    table = np.column_stack([t, y, smooth])
    header = "t,mean_w,smooth_w"
    np.savetxt(
        RES + "pilot_smooth.csv", table, "%.6f", ",", header=header, comments=""
    )
    late = smooth[t >= 50000]
    LOG.append(
        "pilot, smoothed w after 50000 min: min %.1f, max %.1f"
        % (late.min(), late.max())
    )

    second = smooth[t >= t.max() / 2]
    level = second.mean()
    outside = np.where(np.abs(smooth - level) > 0.07 * level)[0]
    V["pilot_level"] = level
    V["pilot_noise"] = 100 * second.std(ddof=1) / level
    V["pilot_first95"] = t[np.argmax(smooth >= 0.95 * level)]
    V["pilot_start7"] = t[outside.max() + 1] if len(outside) else t[0]

    w = runs("qs", "base", "w")
    sigma = w.std(ddof=1)
    need = sigma**2 * 1.96**2 / EPSILON**2
    LOG.append(
        "runs, sigma of base w = %.4f min, m for eps = 10 min: %.1f" % (sigma, need)
    )
    need_t = math.ceil(need)
    quantile = stats.t.ppf(1 - ALPHA / 2, need_t - 1)
    while quantile**2 * sigma**2 / EPSILON**2 > need_t:
        need_t += 1
        quantile = stats.t.ppf(1 - ALPHA / 2, need_t - 1)
    half = ci(w)[1]
    LOG.append("m = 30 gives half width %.3f min" % half)
    V["sigma"] = sigma
    V["runs_need"] = need
    V["runs_need_up"] = math.ceil(need)
    V["runs_need_t"] = need_t
    V["runs"] = len(w)
    V["runs_half"] = half
    V["w_run_min"] = w.min()
    V["w_run_max"] = w.max()


def scenarios():
    mean, half = {}, {}
    for model in ("qs", "pn"):
        for s in SCENARIOS:
            line = []
            for c in COLUMNS:
                m, h = ci(runs(model, s, c))
                mean[model, s, c], half[model, s, c] = m, h
                V[f"{model}_{s}_{c}"], V[f"{model}_{s}_{c}_h"] = m, h
                line.append("%s %.4f +- %.4f" % (c, m, h))
            LOG.append("%s %-5s " % (model, s) + "  ".join(line))
    for s in SCENARIOS:
        same = 0
        for c in COLUMNS[:5]:
            gap = abs(mean["qs", s, c] - mean["pn", s, c])
            same += gap <= half["qs", s, c] + half["pn", s, c]
        LOG.append(
            "overlap of intervals qs and pn, scenario %s: %d of 5" % (s, same)
        )
        V[f"overlap_{s}"] = same

    rho, other = ("rho_c", "rho_t"), ("lq_check", "lq_tune", "w")
    for key, columns in (("rho", rho), ("other", other)):
        ratios = [
            half[m, s, c] / mean[m, s, c]
            for m in ("qs", "pn")
            for s in ("base", "2", "3")
            for c in columns
        ]
        V[f"rel_half_{key}"] = 100 * max(ratios)

    th = {s: theory.theory(**theory.SCENARIOS[s]) for s in SCENARIOS}
    for s in SCENARIOS:
        for key in ("K", "lam", "rho_c", "rho_t"):
            V[f"th_{s}_{key}"] = th[s][key]
    for s in ("base", "1"):
        V[f"th_{s}_bound"] = th[s]["bound"]
        V[f"th_{s}_lam0"] = th[s]["lam0"]
    p = theory.SCENARIOS["base"]["p"]
    V["th_3_rho_s"] = th["3"]["rho_s"]
    V["th_growth"] = th["1"]["lam0"] - th["1"]["bound"]
    V["th_1_share"] = 100 * th["1"]["lam"] / th["1"]["lam0"]
    V["th_service"] = th["base"]["service"]
    V["par_p"] = p
    V["par_p3"] = theory.SCENARIOS["3"]["p"]
    V["par_check"] = theory.CHECK
    V["par_tune"] = theory.TUNE
    V["par_stage_time"] = theory.STAGE_TIME
    V["par_stage_devices"] = theory.STAGE_DEVICES
    V["unit_c"] = theory.CHECK / theory.CONTROLLERS
    V["unit_t"] = p * theory.TUNE / theory.TUNERS
    for model in ("qs", "pn"):
        dev = [
            abs(mean[model, "base", c] - th["base"][c]) for c in ("rho_c", "rho_t")
        ]
        V[f"dev_base_{model}"] = max(dev)
    dev = abs(mean["qs", "base", "rho_t"] - th["base"]["rho_t"])
    V["dev_tune_rel"] = 100 * dev / th["base"]["rho_t"]
    V["p_any_out4"] = 1 - (1 - ALPHA) ** 4
    V["p_any_out12"] = 1 - (1 - ALPHA) ** 12
    hits = {}
    for s in SCENARIOS:
        hits[s] = sum(
            abs(mean[m, s, c] - th[s][c]) <= half[m, s, c]
            for m in ("qs", "pn")
            for c in ("rho_c", "rho_t")
        )
    V["hits_base"] = hits["base"]
    V["hits_stable"] = hits["base"] + hits["2"] + hits["3"]

    lam = mean["qs", "base", "throughput"]
    parts = {
        "wait_c": mean["qs", "base", "lq_check"] / lam,
        "check": mean["qs", "base", "rho_c"] * theory.CONTROLLERS / lam,
        "wait_t": mean["qs", "base", "lq_tune"] / lam,
        "tune": mean["qs", "base", "rho_t"] * theory.TUNERS / lam,
    }
    total = sum(parts.values())
    for key, x in parts.items():
        V[f"comp_{key}"] = x
        V[f"share_{key}"] = 100 * x / total
    V["comp_total"] = total
    V["share_total"] = sum(100 * x / total for x in parts.values())
    V["wait_per_check"] = parts["wait_c"] / th["base"]["K"]
    V["wait_per_tuning"] = parts["wait_t"] / (th["base"]["K"] * p)


def factorial():
    d = pd.read_csv(RES + "factorial.csv")
    n, m = 8, int(d.rep.max())
    x1 = np.array([-1, 1, -1, 1, -1, 1, -1, 1])
    x2 = np.array([-1, -1, 1, 1, -1, -1, 1, 1])
    x3 = np.array([-1, -1, -1, -1, 1, 1, 1, 1])
    x = np.column_stack(
        [np.ones(8), x1, x2, x3, x1 * x2, x1 * x3, x2 * x3, x1 * x2 * x3]
    )
    y = np.array([d[d.point == i].w.to_numpy() for i in range(1, 9)])
    ybar = y.mean(axis=1)
    s2 = y.var(axis=1, ddof=1)
    LOG.append("point means: " + " ".join("%.2f" % v for v in ybar))
    LOG.append("point variances: " + " ".join("%.4g" % v for v in s2))
    for i in range(n):
        V[f"point_{i + 1}"] = ybar[i]
        V[f"point_var_{i + 1}"] = s2[i]

    g = s2.max() / s2.sum()
    g_crit = 1 / (
        1 + (n - 1) / stats.f.ppf(1 - ALPHA / n, m - 1, (n - 1) * (m - 1))
    )
    LOG.append("cochran G = %.4f, G crit = %.4f" % (g, g_crit))
    sy2 = s2.mean()
    fe = n * (m - 1)
    LOG.append("reproducibility variance = %.4f, dof = %d" % (sy2, fe))

    b = x.T @ ybar / n
    t = np.abs(b) * np.sqrt(n * m / sy2)
    t_crit = stats.t.ppf(1 - ALPHA / 2, fe)
    LOG.append("student t crit = %.4f" % t_crit)
    for term, bk, tk in zip(TERMS, b, t):
        verdict = "significant" if tk > t_crit else "not significant"
        LOG.append("%-5s b = %9.4f  t = %8.3f  %s" % (term, bk, tk, verdict))
        V[f"coef_{term}"] = bk
        V[f"stud_{term}"] = tk
    LOG.append(
        "fisher with all significant terms: l = %d, N - l = %d"
        % ((t > t_crit).sum(), n - (t > t_crit).sum())
    )

    ss = float(((ybar - x[:, :4] @ b[:4]) ** 2).sum())
    f1 = ss / (n - 4) / sy2
    f_crit = stats.f.ppf(1 - ALPHA, n - 4, fe)
    LOG.append(
        "fisher linear model l = 4: F1 = %.4f, F2 = %.4f, F crit = %.4f"
        % (f1, m * f1, f_crit)
    )
    V["cochran_g"] = g
    V["cochran_crit"] = g_crit
    V["sy2"] = sy2
    V["fe"] = fe
    V["t_crit"] = t_crit
    V["t_min"] = t.min()
    V["t_max"] = t.max()
    V["f1"] = f1
    V["f2"] = m * f1
    V["f_crit"] = f_crit
    V["points"] = n
    V["point_runs"] = m

    other, other_s2 = np.delete(ybar, BASE), np.delete(s2, BASE)
    V["s2_base"] = s2[BASE]
    V["s2_other_max"] = other_s2.max()
    V["y_base"] = ybar[BASE]
    V["y_other_min"] = other.min()
    V["y_other_max"] = other.max()

    lo, hi = d[["gap", "p", "tune"]].min(), d[["gap", "p", "tune"]].max()
    V["gap_lo"], V["gap_hi"] = lo.gap, hi.gap
    V["p_lo"], V["p_hi"] = lo.p, hi.p
    V["tune_lo"], V["tune_hi"] = lo.tune, hi.tune
    V["gap_up_pct"] = 100 * (hi.gap / lo.gap - 1)
    V["p_down_pct"] = 100 * (1 - lo.p / hi.p)
    V["tune_down_pct"] = 100 * (1 - lo.tune / hi.tune)
    corners = []
    for tune in (lo.tune, hi.tune):
        for p in (lo.p, hi.p):
            for gap in (lo.gap, hi.gap):
                corners.append(theory.theory(p, 0.0, gap=gap, tune=tune))
    V["rho_max_points"] = max(max(c["rho_c"], c["rho_t"]) for c in corners)

    for name, point in (("base", 7), ("p", 5), ("gap", 8)):
        V[f"prop_{name}_w"] = ybar[point - 1]
    V["point_7_h"] = ci(y[BASE])[1]


def complexity():
    d = pd.read_csv(RES + "complexity.csv")
    g = d.groupby("t").agg(ms=("ms", "mean"), events=("events", "mean"))
    slope, _, r, _, _ = stats.linregress(g.index, g.ms)
    LOG.append(
        "complexity, linear fit of time against T, r = %.5f, %.4f ms per 1000 min"
        % (r, slope * 1000)
    )
    for i, (t, row) in enumerate(g.iterrows(), 1):
        LOG.append(
            "T = %8d  time = %8.1f ms  events = %9.0f  %.3f us per event"
            % (t, row.ms, row.events, row.ms * 1000 / row.events)
        )
        V[f"cx_{i}_t"] = t
        V[f"cx_{i}_ms"] = row.ms
        V[f"cx_{i}_events"] = row.events
    last = g.iloc[-1]
    V["complexity_r"] = r
    V["us_per_event"] = last.ms * 1000 / last.events
    V["run_seconds"] = last.ms / 1000


LITTLE = "sojourn time by little's law"
NAMES = {
    ("", "arrived"): "arrived",
    ("", "processed"): "processed",
    ("", "checks"): "checks",
    ("", "checks per tv"): "checks_per_tv",
    ("", "tunings"): "tunings",
    ("", "tunings per check"): "tunings_per_check",
    ("device load", "controllers"): "load_c",
    ("device load", "tuner"): "load_t",
    ("device load", "extra stage"): "load_s",
    ("device load", "mean busy devices"): "busy",
    ("mean queue length", "controllers"): "lq_c",
    ("mean queue length", "tuner"): "lq_t",
    (LITTLE, "mean in system"): "in_system",
    (LITTLE, "throughput"): "throughput",
    (LITTLE, "mean sojourn time"): "w",
}
USED = {
    "base_qs": "arrived processed checks checks_per_tv tunings tunings_per_check "
    "load_c load_t busy lq_c lq_t in_system throughput w",
    "base_pn": "processed load_c load_t busy lq_c lq_t in_system throughput w",
    "1_qs": "arrived processed load_c lq_c",
    "2_qs": "checks_per_tv load_c load_t w",
    "3_qs": "checks_per_tv load_c load_s load_t w",
}


def main_txt():
    raw, scenario, model, section = {}, "", "", ""
    for line in open(RES + "main.txt", encoding="utf-8").read().splitlines():
        if re.match(r"(base|change \d), time", line):
            scenario = line.split(",")[0].replace("change ", "")
        elif line == "queueing system:":
            model, section = "qs", ""
        elif line == "stochastic petri net:":
            model, section = "pn", ""
        elif line.endswith(":"):
            section = line[:-1]
        elif ": " in line:
            name, value = line.split(": ")
            raw[f"{scenario}_{model}_{NAMES[section, name]}"] = float(
                value.split()[0]
            )
    for prefix, keys in USED.items():
        for key in keys.split():
            V[f"main_{prefix}_{key}"] = raw[f"{prefix}_{key}"]
    lost = raw["base_qs_arrived"] - raw["base_qs_processed"]
    V["main_1_share"] = 100 * raw["1_qs_processed"] / raw["1_qs_arrived"]
    V["main_base_wait"] = raw["base_qs_lq_c"] + raw["base_qs_lq_t"]
    V["main_base_diff"] = raw["base_qs_w"] - raw["base_pn_w"]
    V["main_base_served"] = raw["base_qs_busy"]
    V["main_base_lost"] = lost
    V["main_base_lost_share"] = 100 * lost / raw["base_qs_arrived"]


pilot()
scenarios()
factorial()
complexity()
main_txt()
V.update(verify.compare())

open(RES + "analysis.txt", "w", encoding="utf-8").write("\n".join(LOG) + "\n")
with open(RES + "values.csv", "w", encoding="utf-8", newline="") as file:
    writer = csv.writer(file)
    writer.writerow(["key", "value"])
    for key, value in V.items():
        writer.writerow([key, repr(float(value))])
print("\n".join(LOG))
