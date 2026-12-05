import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd

WARMUP = 100

plt.rcParams["svg.fonttype"] = "path"
plt.rcParams["font.size"] = 11

d = pd.read_csv("res/pilot_smooth.csv")
fig, ax = plt.subplots(figsize=(7, 3.5))
ax.plot(d.t / 1000, d.smooth_w, color="black")
ax.axvline(WARMUP, color="gray", linestyle="--")
ax.set_xlabel("Час моделювання, тис. хв")
ax.set_ylabel("Середній час у системі, хв")
ax.grid(True)
fig.tight_layout()
fig.savefig("report/figures/pilot.svg")
