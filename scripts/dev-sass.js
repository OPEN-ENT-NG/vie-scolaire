const fs = require("fs");
const path = require("path");
const {spawn} = require("child_process");

const root = path.resolve(__dirname, "..");
const publicDir = path.join(root, "src/main/resources/public");
const entry = path.join(publicDir, "sass/index.scss");
const output = path.join(publicDir, "css/viescolaire-specifics.css");

if (!fs.existsSync(entry)) {
    console.log(`[sass] pas de point d'entrée (${path.relative(root, entry)}) : rien à surveiller.`);
    process.exit(0);
}

// On Windows, node_modules/.bin/sass is a generated script (sass.cmd), not the binary itself.
const sassBin = path.join(root, "node_modules/.bin", process.platform === "win32" ? "sass.cmd" : "sass");

console.log(`[sass] watch de ${path.relative(root, entry)}`);

const child = spawn(sassBin, ["--load-path=node_modules/", "--no-source-map", "--watch", `${entry}:${output}`], {
    stdio: "inherit",
    cwd: root,
    shell: process.platform === "win32",
});
child.on("error", (err) => {
    console.error(`[sass] impossible de lancer "${sassBin}" : ${err.message}`);
    process.exit(1);
});
child.on("exit", (code) => process.exit(code === null ? 0 : code));
