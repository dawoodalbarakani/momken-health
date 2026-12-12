/** @type {import('next').NextConfig} */
const nextConfig = {
  basePath: "/admin",
  distDir: process.env.MOMKEN_ADMIN_DIST_DIR || ".next",
  reactCompiler: true,
  experimental: { cpus: 2 },
  compiler: { removeConsole: process.env.NODE_ENV === "production" },
};
export default nextConfig;
