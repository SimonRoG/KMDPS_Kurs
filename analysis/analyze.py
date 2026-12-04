import numpy as np
import pandas as pd
from scipy import stats

RES = "res/"
ALPHA = 0.05
WELCH_HALF = 10
TERMS = ["b0", "b1", "b2", "b3", "b12", "b13", "b23", "b123"]


def ci(x):
    x = np.asarray(x, dtype=float)
    return x.mean(), stats.t.ppf(1 - ALPHA / 2, len(x) - 1) * x.std(ddof=1) / np.sqrt(len(x))


def pilot(out):
    d = pd.read_csv(RES + "pilot.csv")
    mean = d.groupby("t")["w"].mean()
    t = mean.index.to_numpy()
    y = mean.to_numpy()
    smooth = np.empty_like(y)
    for k in range(len(y)):
        h = min(k, WELCH_HALF, len(y) - 1 - k)
        smooth[k] = y[k - h : k + h + 1].mean()
    np.savetxt(RES + "pilot_welch.csv", np.column_stack([t, y, smooth]), delimiter=",", header="t,mean_w,smooth_w", comments="", fmt="%.6f")
    out.append("pilot, welch smoothed w after 60000 min: min %.1f, max %.1f" % (smooth[t >= 60000].min(), smooth[t >= 60000].max()))
    w = pd.read_csv(RES + "scenarios.csv")
    w = w[(w.scenario == "base") & (w.model == "qs")]["w"]
    sigma = w.std(ddof=1)
    out.append("runs, sigma of base w = %.4f min, m for eps = 10 min: %.1f" % (sigma, sigma**2 * 1.96**2 / 10**2))
    out.append("m = 30 gives half width %.3f min" % (stats.t.ppf(0.975, 29) * sigma / np.sqrt(30)))


def scenarios(out):
    d = pd.read_csv(RES + "scenarios.csv")
    cols = ["rho_c", "rho_t", "lq_check", "lq_tune", "w", "throughput"]
    for model in ("qs", "pn"):
        for s in ("base", "1", "2", "3"):
            g = d[(d.scenario == s) & (d.model == model)]
            out.append("%s %-5s " % (model, s) + "  ".join("%s %.4f +- %.4f" % ((c,) + ci(g[c])) for c in cols))
    for s in ("base", "1", "2", "3"):
        same = 0
        for c in cols[:5]:
            ma, ha = ci(d[(d.scenario == s) & (d.model == "qs")][c])
            mb, hb = ci(d[(d.scenario == s) & (d.model == "pn")][c])
            same += abs(ma - mb) <= ha + hb
        out.append("overlap of intervals qs and pn, scenario %s: %d of 5" % (s, same))


def growth(out):
    d = pd.read_csv(RES + "growth.csv")
    slopes = [np.polyfit(g.t, g.queue, 1)[0] for _, g in d.groupby("rep")]
    m, h = ci(slopes)
    out.append("scenario 1, growth of the queue to controllers: slope %.4f +- %.4f per min, theory %.4f" % (m, h, 2 / 5.5 + 1 / 30 - 2 / 9))


def factorial(out):
    d = pd.read_csv(RES + "factorial.csv")
    d = d[d.point <= 8]
    n, m = 8, int(d.rep.max())
    x1 = np.array([-1, 1, -1, 1, -1, 1, -1, 1])
    x2 = np.array([-1, -1, 1, 1, -1, -1, 1, 1])
    x3 = np.array([-1, -1, -1, -1, 1, 1, 1, 1])
    x = np.column_stack([np.ones(8), x1, x2, x3, x1 * x2, x1 * x3, x2 * x3, x1 * x2 * x3])
    y = np.array([d[d.point == i].w.to_numpy() for i in range(1, 9)])
    ybar = y.mean(axis=1)
    s2 = y.var(axis=1, ddof=1)
    out.append("point means: " + " ".join("%.2f" % v for v in ybar))
    out.append("point variances: " + " ".join("%.4g" % v for v in s2))
    g = s2.max() / s2.sum()
    g_crit = 1 / (1 + (n - 1) / stats.f.ppf(1 - ALPHA / n, m - 1, (n - 1) * (m - 1)))
    out.append("cochran G = %.4f, G crit = %.4f" % (g, g_crit))
    sy2 = s2.mean()
    fe = n * (m - 1)
    out.append("reproducibility variance = %.4f, dof = %d" % (sy2, fe))
    b = x.T @ ybar / n
    t = np.abs(b) * np.sqrt(n * m / sy2)
    t_crit = stats.t.ppf(1 - ALPHA / 2, fe)
    out.append("student t crit = %.4f" % t_crit)
    for term, bk, tk in zip(TERMS, b, t):
        out.append("%-5s b = %9.4f  t = %8.3f  %s" % (term, bk, tk, "significant" if tk > t_crit else "not significant"))
    out.append("fisher with all significant terms: l = %d, N - l = %d" % ((t > t_crit).sum(), n - (t > t_crit).sum()))
    ss = float(((ybar - x[:, :4] @ b[:4]) ** 2).sum())
    f1 = ss / (n - 4) / sy2
    out.append("fisher linear model l = 4: F1 = %.4f, F2 = %.4f, F crit = %.4f" % (f1, m * f1, stats.f.ppf(1 - ALPHA, n - 4, fe)))


def complexity(out):
    d = pd.read_csv(RES + "complexity.csv")
    g = d.groupby("t").agg(ms=("ms", "mean"), events=("events", "mean"))
    slope, _, r, _, _ = stats.linregress(g.index, g.ms)
    out.append("complexity, linear fit of time against T, r = %.5f, %.4f ms per 1000 min" % (r, slope * 1000))
    for t, row in g.iterrows():
        out.append("T = %8d  time = %8.1f ms  events = %9.0f  %.3f us per event" % (t, row.ms, row.events, row.ms * 1000 / row.events))


lines = []
pilot(lines)
scenarios(lines)
growth(lines)
factorial(lines)
complexity(lines)
open(RES + "analysis.txt", "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("\n".join(lines))
