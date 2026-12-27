import { BASE_WEB_URL } from '../theme/colors';

export interface AuthTokens {
  access_token: string;
  token_type?: string;
  refresh_token?: string;
}

export interface UserRole {
  name?: string;
  description?: string;
}

export interface UserProfile {
  id: number;
  username?: string;
  nickname?: string;
  name?: string;
  email?: string;
  phone?: string;
  avatar?: string;
  bio?: string;
  role?: UserRole | string;
  level?: number;
  total_exp?: number;
  level_progress?: number;
}

export interface StudyAnchor {
  headingId?: string;
  heading_id?: string;
  scrollTop?: number;
  scroll_top?: number;
}

export interface EnrolledCourseSummary {
  id: number;
  title: string;
  subtitle?: string;
  slug?: string;
  coverImage?: string;
  cover_image?: string;
  isFree?: boolean | number;
  is_free?: boolean | number;
  courseType?: string;
  type?: string;
  promotionDisplayVersion?: string;
  promotion_display_version?: string;
}

export interface CourseEnrollment {
  id: number;
  courseId?: number;
  course_id?: number;
  progress?: number;
  progress_percentage?: number;
  completedLessonsCount?: number;
  completed_lessons_count?: number;
  totalLessonsCount?: number;
  total_lessons_count?: number;
  isCompleted?: boolean | number;
  is_completed?: boolean | number;
  lastStudiedLessonId?: number | null;
  last_studied_lesson_id?: number | null;
  lastStudyAnchor?: StudyAnchor | string | null;
  last_study_anchor?: StudyAnchor | string | null;
  lastStudiedAt?: string | null;
  last_studied_at?: string | null;
  course?: EnrolledCourseSummary;
}

export interface PublicCourse {
  id: number;
  title: string;
  subtitle?: string;
  description?: string;
  slug?: string;
  cover_image?: string;
  coverImage?: string;
  is_free?: boolean | number;
  isFree?: boolean | number;
  price?: number | string | null;
  original_price?: number | string | null;
  type?: string;
  category?: string;
  author_name?: string;
  student_count?: number;
  lesson_count?: number;
  promotion_display_version?: string;
}

export interface PublicCoursePage {
  items: PublicCourse[];
  total?: number;
  page?: number;
  page_size?: number;
  total_pages?: number;
}

export interface CourseLesson {
  id: number;
  title: string;
  order_index?: number;
  sort_order?: number;
  is_free?: boolean | number;
  is_free_preview?: boolean | number;
  is_preview?: boolean | number;
  duration?: number;
  lesson_type?: string;
  has_video?: boolean;
}

export interface CourseChapter {
  id: number;
  title: string;
  description?: string;
  order_index?: number;
  sort_order?: number;
  lessons?: CourseLesson[];
}

export interface QaAuthor {
  id?: number;
  name?: string;
  nickname?: string;
  username?: string;
  avatar?: string;
}

export interface QaQuestion {
  id: number;
  title: string;
  content?: string;
  summary?: string;
  created_at?: string;
  updated_at?: string;
  view_count?: number;
  views?: number;
  comment_count?: number;
  answer_count?: number;
  like_count?: number;
  is_resolved?: boolean | number;
  tags?: string[];
  course_id?: number;
  course_title?: string;
  author?: QaAuthor;
}

export interface QaComment {
  id: number;
  content: string;
  created_at?: string;
  like_count?: number;
  is_accepted?: boolean | number;
  author?: QaAuthor;
}

export interface BlogPost {
  id: number;
  slug: string;
  title: string;
  summary?: string;
  excerpt?: string;
  body_markdown?: string;
  content?: string;
  cover_image?: string;
  published_at?: string;
  created_at?: string;
  view_count?: number;
  tags?: string[];
  author?: QaAuthor;
}

export interface ReadingLaterItem {
  courseId: number;
  lessonId: number;
  courseTitle: string;
  lessonTitle: string;
  savedAt: number;
}

export function resolveAbsoluteUrl(url?: string | null): string | undefined {
  if (!url) return undefined;
  const trimmed = url.trim();
  if (!trimmed) return undefined;
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
    return trimmed;
  }
  if (trimmed.startsWith('//')) {
    return `https:${trimmed}`;
  }
  return trimmed.startsWith('/') ? `${BASE_WEB_URL}${trimmed}` : `${BASE_WEB_URL}/${trimmed}`;
}

export function isTruthyFlag(val: boolean | number | undefined | null): boolean {
  return val === true || val === 1;
}

export function formatVersion(ver?: string | null): string | undefined {
  if (!ver) return undefined;
  const trimmed = ver.trim();
  if (!trimmed) return undefined;
  return /^[vV]/.test(trimmed) ? trimmed : `v${trimmed}`;
}

export function extractAnchorHeading(
  anchor?: StudyAnchor | string | null
): string | undefined {
  if (!anchor) return undefined;
  if (typeof anchor === 'string') {
    const trimmed = anchor.trim();
    if (!trimmed) return undefined;
    try {
      const parsed = JSON.parse(trimmed) as StudyAnchor;
      return parsed.headingId || parsed.heading_id || undefined;
    } catch {
      return trimmed;
    }
  }
  return anchor.headingId || anchor.heading_id || undefined;
}

export function cleanQaContent(raw?: string | null): string {
  if (!raw) return '';
  return raw
    .split('<<<LF_QA_FIELDS_SEP_v1>>>')
    .map((part) => part.trim())
    .filter(Boolean)
    .join('\n\n');
}

export function getRoleLabel(role?: UserRole | string): string {
  if (!role) return '学习者';
  if (typeof role === 'string') return role;
  return role.description || role.name || '学习者';
}

export function getDisplayName(user?: UserProfile | QaAuthor | null): string {
  if (!user) return '匿名用户';
  const u = user as UserProfile & QaAuthor;
  return u.nickname || u.name || u.username || '逻辑帧用户';
}

export function formatShortDate(iso?: string | null): string {
  if (!iso) return '';
  try {
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return iso.slice(0, 10);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  } catch {
    return iso.slice(0, 10);
  }
}
