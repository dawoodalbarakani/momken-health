import packageJson from "../../package.json";

const currentYear = new Date().getFullYear();

export const APP_CONFIG = {
  name: "Momken Health",
  url: "http://127.0.0.1:13002",
  repository: "https://github.com/arhamkhnz/next-shadcn-admin-dashboard",
  version: packageJson.version,
  copyright: `© ${currentYear}, Momken Health.`,
  meta: {
    title: "Momken Health Admin",
    description: "Momken Health platform administration.",
  },
};
