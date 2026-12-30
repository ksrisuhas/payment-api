"""Guard against a successful command that scanned no Maven components."""
import json
from pathlib import Path

bom = json.loads(Path("target/bom.json").read_text())
report = json.loads(Path("target/scan.json").read_text())
components = [x for x in bom["components"] if x.get("purl", "").startswith("pkg:maven/")]
results = report.get("Results") or []
packages = [p for result in results for p in result.get("Packages") or []]
print(f"Inventory: {len(components)} Maven dependencies, {len(packages)} scanned packages")
if len(components) < 10 or len(packages) < len(components) * 0.9:
    raise SystemExit("Dependency inventory was empty or incomplete")
findings = [v for result in results for v in result.get("Vulnerabilities") or []
            if v["Severity"] in ("HIGH", "CRITICAL")]
for v in findings:
    print(v["PkgName"], v["InstalledVersion"], v["VulnerabilityID"], v["Severity"],
          "fixed in", v.get("FixedVersion", "pending"))
if findings:
    raise SystemExit("Review high and critical findings")
