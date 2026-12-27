export type AppFlavorId = 'native' | 'flutter' | 'rn-expo';

export interface AppFlavor {
  id: AppFlavorId;
  label: string;
  subtitle: string;
  branch: string;
  tagPrefix: string;
  actionsUrl: string;
}

export const APP_FLAVORS: AppFlavor[] = [
  {
    id: 'native',
    label: '原生版',
    subtitle: 'Kotlin + Jetpack Compose',
    branch: 'main',
    tagPrefix: 'v',
    actionsUrl:
      'https://github.com/sunshu/LogameeApp/actions/workflows/android-build.yml',
  },
  {
    id: 'flutter',
    label: 'Flutter 版',
    subtitle: 'Flutter 3 + Dart（支持 iOS/Android）',
    branch: 'flutter',
    tagPrefix: 'flutter-v',
    actionsUrl:
      'https://github.com/sunshu/LogameeApp/actions/workflows/flutter-build.yml',
  },
  {
    id: 'rn-expo',
    label: 'RN Expo 版',
    subtitle: 'React Native + Expo（支持 iOS/Android）',
    branch: 'rn-expo',
    tagPrefix: 'rn-v',
    actionsUrl:
      'https://github.com/sunshu/LogameeApp/actions/workflows/rn-build.yml',
  },
];

export interface AppUpdateInfo {
  flavor: AppFlavor;
  tagName: string;
  releaseNotes: string;
  releasePageUrl: string;
  apkDownloadUrl: string | null;
  isPublishedRelease: boolean;
}

interface GitHubAsset {
  name?: string;
  browser_download_url?: string;
}

interface GitHubRelease {
  tag_name?: string;
  html_url?: string;
  body?: string;
  assets?: GitHubAsset[];
}

export const ALL_RELEASES_WEB = 'https://github.com/sunshu/LogameeApp/releases';
const CF_MIRROR_BASE = 'https://logame-dl.danbaokid.com';
const CF_RELEASES_API = `${CF_MIRROR_BASE}/api/releases`;
const RELEASES_API =
  'https://api.github.com/repos/sunshu/LogameeApp/releases?per_page=20';

const MIRROR_PREFIXES = [
  `${CF_MIRROR_BASE}/`,
  'https://logame-dl.sunshuformate.workers.dev/',
  'https://ghfast.top/',
];

export function applyMirrorUrl(rawUrl: string, preferMirror: boolean): string {
  if (preferMirror && rawUrl.startsWith('https://github.com/')) {
    return `${MIRROR_PREFIXES[0]}${rawUrl}`;
  }
  return rawUrl;
}

export async function checkFlavorRelease(
  flavor: AppFlavor
): Promise<AppUpdateInfo> {
  for (const endpoint of [CF_RELEASES_API, RELEASES_API]) {
    try {
      const res = await fetch(endpoint, {
        headers: {
          Accept: 'application/vnd.github+json',
          'User-Agent': 'LogameeApp-RN/0.1.0',
        },
      });
      if (!res.ok) continue;
      const releases = (await res.json()) as GitHubRelease[];
      const matched = releases.find((r) => {
        const tag = (r.tag_name || '').toLowerCase();
        const assets = r.assets || [];
        if (flavor.id === 'native') {
          return (
            tag.startsWith('v') && !tag.includes('flutter') && !tag.includes('rn')
          );
        }
        const kw = flavor.id === 'flutter' ? 'flutter' : 'rn';
        return (
          tag.startsWith(flavor.tagPrefix) ||
          assets.some((a) => {
            const name = (a.name || '').toLowerCase();
            return name.endsWith('.apk') && name.includes(kw);
          })
        );
      });

      if (matched) {
        const assets = matched.assets || [];
        const kw =
          flavor.id === 'flutter'
            ? 'flutter'
            : flavor.id === 'rn-expo'
              ? 'rn'
              : '';
        const apk =
          assets.find((a) => {
            const name = (a.name || '').toLowerCase();
            if (!name.endsWith('.apk')) return false;
            if (!kw) return !name.includes('flutter') && !name.includes('-rn-');
            return name.includes(kw);
          }) ||
          assets.find((a) => (a.name || '').toLowerCase().endsWith('.apk'));

        const cleanNotes = (matched.body || '')
          .split('\n')
          .map((l) => l.trim())
          .filter(
            (l) =>
              l.length > 0 &&
              !l.startsWith('![') &&
              !l.includes('api.qrserver.com') &&
              !l.startsWith('https://github.com/')
          )
          .map((l) => l.replace(/^#+\s*/, '').replace(/\*\*/g, ''))
          .join('\n')
          .trim();

        return {
          flavor,
          tagName: matched.tag_name || `${flavor.tagPrefix}0.1.0`,
          releaseNotes:
            cleanNotes ||
            `${flavor.label}（${flavor.subtitle}）最新版本，包含体验优化与问题修复。`,
          releasePageUrl: matched.html_url || flavor.actionsUrl,
          apkDownloadUrl: apk?.browser_download_url || null,
          isPublishedRelease: true,
        };
      }
    } catch {
      // Try next endpoint
    }
  }

  return {
    flavor,
    tagName: `${flavor.branch} 分支`,
    releaseNotes: `${flavor.label}（${flavor.subtitle}）暂未检测到已发布的正式 Release，或当前网络无法直连 GitHub API。\n\n点击下方按钮可前往 GitHub Actions 下载最新 Android APK / iOS IPA。`,
    releasePageUrl: flavor.actionsUrl,
    apkDownloadUrl: null,
    isPublishedRelease: false,
  };
}
