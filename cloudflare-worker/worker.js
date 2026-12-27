/**
 * LogameeApp 专属 Cloudflare Worker 加速代理
 * 仅允许代理 sunshu/LogameeApp 的 Releases API 与安装包下载，防止被第三方滥用。
 *
 * 路由说明：
 *   1. GET /api/releases                   -> 代理 GitHub Releases 列表（支持缓存 120s，避免 403 限流）
 *   2. GET /download/<tag>/<filename>      -> 流式代理 Release APK / IPA 下载（自动跟随 302 到 objects.githubusercontent.com）
 *   3. GET /https://github.com/sunshu/LogameeApp/... -> 兼容前缀镜像格式
 */

const REPO = 'sunshu/LogameeApp';
const ALLOWED_GITHUB_PREFIX = `https://github.com/${REPO}/`;
const ALLOWED_API_URL = `https://api.github.com/repos/${REPO}/releases?per_page=20`;

export default {
  async fetch(request) {
    const url = new URL(request.url);
    const path = url.pathname;

    // CORS preflight
    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }

    // 1. Health check
    if (path === '/' || path === '/health') {
      return jsonResponse({
        ok: true,
        service: 'LogameeApp Cloudflare Mirror',
        repo: REPO,
        endpoints: ['/api/releases', '/download/<tag>/<filename>'],
      });
    }

    // 2. GitHub Releases API proxy (cached 2 minutes at Cloudflare edge)
    if (path === '/api/releases') {
      const upstream = await fetch(ALLOWED_API_URL, {
        headers: {
          Accept: 'application/vnd.github+json',
          'User-Agent': 'LogameeApp-Cloudflare-Mirror/1.0',
        },
        cf: { cacheTtl: 120, cacheEverything: true },
      });
      const body = await upstream.arrayBuffer();
      return new Response(body, {
        status: upstream.status,
        headers: {
          'Content-Type': 'application/json; charset=utf-8',
          'Cache-Control': 'public, max-age=120',
          ...corsHeaders(),
        },
      });
    }

    // 3. Direct /download/<tag>/<filename>
    let targetUrl = null;
    if (path.startsWith('/download/')) {
      const rest = path.slice('/download/'.length);
      if (rest && !rest.includes('..')) {
        targetUrl = `https://github.com/${REPO}/releases/download/${rest}`;
      }
    } else if (path.startsWith('/https://github.com/')) {
      const candidate = path.slice(1);
      if (candidate.startsWith(ALLOWED_GITHUB_PREFIX)) {
        targetUrl = candidate;
      }
    }

    if (!targetUrl) {
      return jsonResponse({ error: 'Not allowed. Only sunshu/LogameeApp assets are permitted.' }, 403);
    }

    // Follow GitHub 302 redirect to objects.githubusercontent.com server-side and stream to client
    const upstream = await fetch(targetUrl, {
      method: request.method === 'HEAD' ? 'HEAD' : 'GET',
      redirect: 'follow',
      headers: {
        'User-Agent': 'LogameeApp-Cloudflare-Mirror/1.0',
      },
    });

    const headers = new Headers();
    const passHeaders = ['content-type', 'content-length', 'content-disposition', 'etag', 'last-modified'];
    for (const h of passHeaders) {
      const val = upstream.headers.get(h);
      if (val) headers.set(h, val);
    }
    headers.set('Cache-Control', 'public, max-age=3600');
    for (const [k, v] of Object.entries(corsHeaders())) {
      headers.set(k, v);
    }

    return new Response(upstream.body, {
      status: upstream.status,
      headers,
    });
  },
};

function corsHeaders() {
  return {
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, HEAD, OPTIONS',
    'Access-Control-Allow-Headers': '*',
  };
}

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data, null, 2), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      ...corsHeaders(),
    },
  });
}
