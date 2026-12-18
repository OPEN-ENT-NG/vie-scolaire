/**
 * Local development server (see README "Développement local").
 *
 *   Browser ──▶ http://localhost:3000/viescolaire
 *                 │
 *                 ├─ /viescolaire/public/**  → local disk (dist/, js/, css/, template/, templates/, img/)
 *                 ├─ /viescolaire/i18n       → local src/main/resources/i18n/<lang>.json
 *                 └─ everything else         → proxied to the recette (page, ng-app.js, theme,
 *                                               i18n, API, other modules) with the .env session
 *
 * Built from the frontend-toolkit skill `legacy-webpack-dev-proxy`.
 */
const {exec} = require("child_process");
const fs = require("fs");
const path = require("path");
const httpProxy = require("http-proxy");
const browserSync = require("browser-sync").create();

const APP_ADDRESS = "/viescolaire";
// Compiled by `pnpm watch:sass` (scripts/dev-sass.js)
const LOCAL_CSS = "css/viescolaire-specifics.css";
const PORT = Number(process.env.PORT) || 3000;

// Homemade .env parser (no dotenv dependency), pattern taken from entcore/admin.
const parseEnvFile = (content) => {
    const result = {};
    for (const line of content.split(/\r?\n/)) {
        const trimmed = line.trim();
        if (!trimmed || trimmed.startsWith("#")) continue;
        const eqIndex = trimmed.indexOf("=");
        if (eqIndex === -1) continue;
        const key = trimmed.slice(0, eqIndex).trim();
        let value = trimmed.slice(eqIndex + 1).trim();
        if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.slice(1, -1);
        }
        result[key] = value;
    }
    return result;
};

const envPath = path.resolve(__dirname, ".env");
if (!fs.existsSync(envPath)) {
    console.error(
        "Fichier .env manquant. Copiez .env.template en .env puis lancez `dev-auth-fetcher connect` (ou le skill auth-user-frontend)."
    );
    process.exit(1);
}
const {VITE_RECETTE, VITE_XSRF_TOKEN, VITE_ONE_SESSION_ID} = parseEnvFile(fs.readFileSync(envPath, "utf-8"));
if (!VITE_RECETTE) {
    console.error("VITE_RECETTE manquant dans .env");
    process.exit(1);
}

// dev-auth-fetcher sometimes writes the URL with a trailing slash, which would produce `//viescolaire` (404)
const recette = VITE_RECETTE.replace(/\/+$/, "");
const cookie = `oneSessionId=${VITE_ONE_SESSION_ID}; authenticated=true; XSRF-TOKEN=${VITE_XSRF_TOKEN}`;
const publicDir = path.resolve(__dirname, "src/main/resources/public");

const proxy = httpProxy.createProxyServer({
    target: recette,
    changeOrigin: true,
    secure: true,
    // HTML documents are rewritten by hand (browser-sync client + local CSS injection), so http-proxy must
    // not touch the response. autoRewrite/protocolRewrite would be inert: redirects are rewritten below.
    selfHandleResponse: true,
});

// Only navigation documents are rewritten: Angular partial templates are text/html too and would otherwise
// each get a copy of the browser-sync client.
const wantsHtmlDocument = (req) => (req.headers.accept || "").indexOf("text/html") !== -1;

proxy.on("proxyReq", (proxyReq, req) => {
    proxyReq.setHeader("cookie", cookie);
    proxyReq.setHeader("X-XSRF-TOKEN", VITE_XSRF_TOKEN || "");
    // Uncompressed response so that it can be rewritten (HTML documents only)
    if (wantsHtmlDocument(req)) proxyReq.setHeader("accept-encoding", "identity");
});

// The local server is http, the recette https: keep recette redirects (e.g. /auth/login on expired session)
// on the local server, otherwise the browser lands on https://localhost:3000. Never rewrite other hosts (SSO).
const REDIRECT_STATUS = /^201|30(1|2|7|8)$/;
function rewriteRedirectLocation(proxyRes, req) {
    const rawLocation = proxyRes.headers["location"];
    if (!REDIRECT_STATUS.test(proxyRes.statusCode) || !rawLocation) return;
    const redirect = new URL(rawLocation, recette);
    if (redirect.host !== new URL(recette).host) return;
    redirect.protocol = "http:";
    redirect.host = req.headers["host"];
    proxyRes.headers["location"] = redirect.toString();
}

// An expired session only shows up as this redirect: say it explicitly instead of a silent blank page.
let sessionExpiredLogged = false;
proxy.on("proxyRes", (proxyRes, req, res) => {
    rewriteRedirectLocation(proxyRes, req);

    const location = proxyRes.headers["location"];
    if (!sessionExpiredLogged && location && location.indexOf("/auth/login") !== -1) {
        sessionExpiredLogged = true;
        console.error(
            "\nSession recette expirée (redirection vers /auth/login).\n" +
            "Régénérer le .env avec `dev-auth-fetcher connect`, puis relancer.\n"
        );
    }
    // Pin the response set-cookie: prevents the recette from rotating the session
    proxyRes.headers["set-cookie"] = [
        `oneSessionId=${VITE_ONE_SESSION_ID}`,
        `XSRF-TOKEN=${VITE_XSRF_TOKEN}`,
        "authenticated=true",
    ];

    const contentType = proxyRes.headers["content-type"] || "";
    const rewritable = wantsHtmlDocument(req)
        && contentType.indexOf("text/html") !== -1
        && !proxyRes.headers["content-encoding"];

    if (!rewritable) {
        res.writeHead(proxyRes.statusCode, proxyRes.headers);
        proxyRes.pipe(res);
        return;
    }

    const chunks = [];
    proxyRes.on("data", (chunk) => chunks.push(chunk));
    proxyRes.on("end", () => {
        let body = Buffer.concat(chunks).toString("utf8");
        const injection = buildInjection();
        body = body.indexOf("</head>") !== -1 ? body.replace("</head>", injection + "</head>") : body + injection;

        const headers = Object.assign({}, proxyRes.headers);
        // Sent in one block: keeping transfer-encoding with a new content-length is ambiguous (RFC 7230 3.3.3)
        delete headers["transfer-encoding"];
        headers["content-length"] = Buffer.byteLength(body);
        res.writeHead(proxyRes.statusCode, headers);
        res.end(body);
    });
});

proxy.on("error", (err, req, res) => {
    console.error("Erreur proxy vers la recette :", err.message);
    if (!res.headersSent) res.writeHead(502, {"Content-Type": "text/plain"});
    res.end("Erreur de proxy vers la recette : " + err.message);
});

// The application CSS is not served from /viescolaire/public/css/: it is compiled into the skin theme.css
// (ode-themes) that ng-app.js adds to <head>. Without this injection, compiling sass locally has no effect.
const localCssPath = path.join(publicDir, LOCAL_CSS);

// Checked on EVERY request: `pnpm dev` starts watch:sass and dev:server in parallel, so on a fresh clone
// the server may start before the first sass compilation.
const hasLocalCss = () => fs.existsSync(localCssPath);
const localCssSnippet = () => `<script>(function () {
    var ID = 'dev-local-css';
    var observer;
    function link() {
        var el = document.getElementById(ID);
        if (!el) {
            el = document.createElement('link');
            el.id = ID;
            el.rel = 'stylesheet';
            el.href = '${APP_ADDRESS}/public/${LOCAL_CSS}';
            document.head.appendChild(el);
        }
        return el;
    }
    function place() {
        // ng-app.js inserts #theme later; the last <link> wins at equal specificity. Place ours right after
        // #theme once, then stop observing (would fight with browser-sync hot CSS replacement otherwise).
        var theme = document.getElementById('theme');
        if (!theme) return;
        var el = link();
        if (theme.compareDocumentPosition(el) & Node.DOCUMENT_POSITION_PRECEDING) {
            theme.parentNode.insertBefore(el, theme.nextSibling);
        }
        if (observer) observer.disconnect();
    }
    link();
    observer = new MutationObserver(place);
    observer.observe(document.head, {childList: true});
    place();
})();</script>`;

if (!hasLocalCss()) {
    console.warn(
        `\n[!] ${LOCAL_CSS} pas encore construit : la CSS du thème de la recette est\n` +
        `    utilisée à la place. Prise en compte au chargement de page suivant, une\n` +
        `    fois que \`pnpm watch:sass\` l'aura compilée — pas de redémarrage requis.\n`
    );
}

// Dev-only mock (same idea as entcore/admin proxy-mocks/local-i18n-fr.mock.js): serve the module i18n from the
// local src/main/resources/i18n/*.json instead of the recette, so new keys show up before being deployed.
// The language follows Accept-Language like the backend (fr by default). Platform/theme overrides merged by the
// backend are not applied; other modules' i18n (/presences/i18n, /i18n...) still come from the recette.
const I18N_ROUTE = `${APP_ADDRESS}/i18n`;
const i18nDir = path.resolve(__dirname, "src/main/resources/i18n");
const localI18nMock = (req, res, next) => {
    const pathname = req.url.split("?")[0];
    if (req.method !== "GET" || pathname !== I18N_ROUTE) return next();
    const lang = (req.headers["accept-language"] || "").trim().slice(0, 2).toLowerCase();
    const file = path.join(i18nDir, `${lang}.json`);
    const localFile = fs.existsSync(file) ? file : path.join(i18nDir, "fr.json");
    try {
        const body = fs.readFileSync(localFile, "utf-8");
        res.writeHead(200, {"Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store"});
        res.end(body);
    } catch (e) {
        console.error("Lecture du fichier i18n local impossible :", e.message);
        res.writeHead(500, {"Content-Type": "application/json; charset=utf-8"});
        res.end(JSON.stringify({error: "Failed to read local i18n file"}));
    }
};

// Added to the proxied page <head>. browser-sync runs in snippet mode (no server/proxy option): without this
// manual injection of its client, `files` would never have a client to send reload orders to.
function buildInjection() {
    return (hasLocalCss() ? localCssSnippet() : "") + (browserSync.getOption("snippet") || "");
}

browserSync.init(
    {
        port: PORT,
        // The proxy injects a real session: listen on the local machine only.
        listen: "localhost",
        startPath: APP_ADDRESS,
        // browser-sync silently forces open=false in snippet mode: the browser is opened manually below.
        open: false,
        ui: false,
        ghostMode: false,
        notify: false,
        // Local dist/, js/, css/, template(s)/, img/; a local 404 falls through to the proxy.
        // serve-static options must be set on the entry itself (global serveStaticOptions is ignored).
        serveStatic: [
            {
                route: `${APP_ADDRESS}/public`,
                dir: publicDir,
                options: {
                    cacheControl: false,
                    setHeaders: (res) => res.setHeader("Cache-Control", "no-store"),
                },
            },
        ],
        middleware: [
            localI18nMock,
            // Catch-all: everything not served locally goes to the recette
            (req, res) => proxy.web(req, res),
        ],
        // Reload on bundle rebuild or template change; .css files are hot-injected without reload.
        files: [
            "src/main/resources/public/dist/*.js",
            "src/main/resources/public/js/behaviours.js",
            "src/main/resources/public/template/**/*.html",
            "src/main/resources/public/templates/**/*.html",
            "src/main/resources/public/css/*.css",
            "src/main/resources/i18n/*.json",
        ],
        watchEvents: ["change", "add"],
        reloadDebounce: 500,
    },
    () => {
        const appUrl = `http://localhost:${browserSync.getOption("port")}${APP_ADDRESS}`;
        console.log("\n  Recette    : " + recette);
        console.log("  Application: " + appUrl + "\n");
        const opener = process.platform === "darwin" ? "open" : process.platform === "win32" ? 'start ""' : "xdg-open";
        exec(`${opener} "${appUrl}"`, (err) => {
            if (err) console.log("Ouvrir manuellement : " + appUrl);
        });
    }
);
