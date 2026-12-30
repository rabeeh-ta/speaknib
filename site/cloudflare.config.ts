// speaknib.com: `npm run site:deploy` builds the pages and uploads them.
export default {
  worker: {
    name: "speaknib",
    compatibilityDate: "2026-12-30",
    domains: ["speaknib.com", "www.speaknib.com"],
    assets: { notFoundHandling: "404-page", htmlHandling: "auto-trailing-slash" },
  },
};
