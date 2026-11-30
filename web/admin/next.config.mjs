/** @type {import('next').NextConfig} */
const nextConfig = {
  reactCompiler: true,
  compiler: { removeConsole: process.env.NODE_ENV === "production" },
  async rewrites() {
    return [{ source: "/api/backend/:path*", destination: "http://127.0.0.1:18088/:path*" }];
  },
  async redirects() {
    return [{ source: "/dashboard", destination: "/dashboard/overview", permanent: false }];
  },
};
export default nextConfig;
