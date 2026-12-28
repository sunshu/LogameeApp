import { API_BASE_URL, BASE_WEB_URL } from '../theme/colors';
import {
  AuthTokens,
  BlogPost,
  CourseChapter,
  CourseEnrollment,
  PublicCourse,
  PublicCoursePage,
  QaComment,
  QaQuestion,
  UserProfile,
} from '../types/api';
import {
  getAuthTokens,
  getCachedJson,
  saveAuthTokens,
  saveCurrentUser,
  setCachedJson,
} from './storage';

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

type SessionExpiredListener = () => void;
const sessionExpiredListeners = new Set<SessionExpiredListener>();

export function onSessionExpired(listener: SessionExpiredListener): () => void {
  sessionExpiredListeners.add(listener);
  return () => {
    sessionExpiredListeners.delete(listener);
  };
}

async function request<T>(
  path: string,
  options: {
    method?: 'GET' | 'POST' | 'PUT';
    body?: Record<string, unknown>;
    referer?: string;
    cacheKey?: string;
  } = {}
): Promise<T> {
  const tokens = await getAuthTokens();
  const headers: Record<string, string> = {
    Accept: 'application/json, */*',
    'Content-Type': 'application/json',
    Referer: options.referer || `${BASE_WEB_URL}/`,
    'User-Agent':
      'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
  };
  if (tokens?.access_token) {
    headers.Authorization = `Bearer ${tokens.access_token}`;
  }

  const res = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method || 'GET',
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined,
  });

  if (
    res.status === 401 &&
    tokens?.access_token &&
    !path.endsWith('/auth/login')
  ) {
    sessionExpiredListeners.forEach((fn) => fn());
  }

  if (!res.ok) {
    let message = `请求失败 (${res.status})`;
    try {
      const errData = (await res.json()) as { detail?: string; message?: string };
      if (typeof errData.detail === 'string') message = errData.detail;
      else if (typeof errData.message === 'string') message = errData.message;
    } catch {
      // keep default message
    }
    throw new ApiError(res.status, message);
  }

  const data = (await res.json()) as T;
  if (options.cacheKey) {
    void setCachedJson(options.cacheKey, data);
  }
  return data;
}

export async function login(account: string, password: string): Promise<UserProfile> {
  const tokens = await request<AuthTokens>('/auth/login', {
    method: 'POST',
    body: { account, password },
    referer: `${BASE_WEB_URL}/login?redirect=%2F`,
  });
  await saveAuthTokens({
    access_token: tokens.access_token,
    refresh_token: tokens.refresh_token,
    token_type: tokens.token_type || 'bearer',
  });
  const profile = await fetchProfile();
  return profile;
}

export async function fetchProfile(): Promise<UserProfile> {
  try {
    const profile = await request<UserProfile>('/users/me/profile', {
      cacheKey: 'user_profile',
    });
    await saveCurrentUser(profile);
    return profile;
  } catch {
    const me = await request<UserProfile>('/auth/me', {
      cacheKey: 'user_profile',
    });
    await saveCurrentUser(me);
    return me;
  }
}

export async function getCachedMyCourses(): Promise<CourseEnrollment[] | null> {
  return getCachedJson<CourseEnrollment[]>('my_courses');
}

export async function fetchMyCourses(): Promise<CourseEnrollment[]> {
  const data = await request<CourseEnrollment[] | { items?: CourseEnrollment[] }>(
    '/course-enrollments/my-courses',
    { referer: `${BASE_WEB_URL}/courses`, cacheKey: 'my_courses' }
  );
  return Array.isArray(data) ? data : data.items || [];
}

export async function getCachedPublicCourses(
  freeOnly: boolean
): Promise<PublicCourse[] | null> {
  const cached = await getCachedJson<PublicCoursePage | PublicCourse[]>(
    freeOnly ? 'courses_free' : 'courses_paid'
  );
  if (!cached) return null;
  return Array.isArray(cached) ? cached : cached.items || [];
}

export async function fetchPublicCourses(freeOnly: boolean): Promise<PublicCourse[]> {
  const path = freeOnly
    ? '/courses/public?type=digital&is_free=true&skip=0&limit=48'
    : '/courses/public?exclude_free_digital=true&skip=0&limit=24';
  const data = await request<PublicCoursePage | PublicCourse[]>(path, {
    referer: freeOnly ? `${BASE_WEB_URL}/free-textbooks` : `${BASE_WEB_URL}/courses`,
    cacheKey: freeOnly ? 'courses_free' : 'courses_paid',
  });
  return Array.isArray(data) ? data : data.items || [];
}

export async function fetchCourseDetail(courseId: number): Promise<PublicCourse> {
  return request<PublicCourse>(`/courses/${courseId}`, {
    referer: `${BASE_WEB_URL}/course-intermediate/${courseId}`,
    cacheKey: `course_${courseId}`,
  });
}

export async function getCachedCourseChapters(
  courseId: number
): Promise<CourseChapter[] | null> {
  return getCachedJson<CourseChapter[]>(`course_${courseId}_chapters`);
}

export async function fetchCourseChapters(courseId: number): Promise<CourseChapter[]> {
  const data = await request<CourseChapter[] | { items?: CourseChapter[] }>(
    `/courses/${courseId}/chapters`,
    {
      referer: `${BASE_WEB_URL}/course-intermediate/${courseId}`,
      cacheKey: `course_${courseId}_chapters`,
    }
  );
  return Array.isArray(data) ? data : data.items || [];
}

export async function fetchCompletedLessons(courseId: number): Promise<number[]> {
  try {
    const data = await request<number[] | { completed_lesson_ids?: number[]; lesson_ids?: number[] }>(
      `/course-enrollments/course/${courseId}/completed-lessons`,
      { referer: `${BASE_WEB_URL}/course-intermediate/${courseId}` }
    );
    if (Array.isArray(data)) return data;
    return data.completed_lesson_ids || data.lesson_ids || [];
  } catch {
    return [];
  }
}

export async function fetchEnrollmentByCourse(
  courseId: number
): Promise<CourseEnrollment | null> {
  try {
    return await request<CourseEnrollment>(
      `/course-enrollments/by-course/${courseId}`,
      { referer: `${BASE_WEB_URL}/course-intermediate/${courseId}` }
    );
  } catch {
    return null;
  }
}

export async function getCachedQaQuestions(
  sortBy: 'latest' | 'hot',
  courseId?: number
): Promise<QaQuestion[] | null> {
  const key = courseId ? `qa_c${courseId}_${sortBy}` : `qa_all_${sortBy}`;
  const cached = await getCachedJson<QaQuestion[] | { items?: QaQuestion[] }>(key);
  if (!cached) return null;
  return Array.isArray(cached) ? cached : cached.items || [];
}

export async function fetchQaQuestions(
  sortBy: 'latest' | 'hot' = 'latest',
  courseId?: number,
  page = 1,
  limit = 20
): Promise<QaQuestion[]> {
  const courseQuery = courseId ? `&course_id=${courseId}` : '';
  const key = courseId ? `qa_c${courseId}_${sortBy}` : `qa_all_${sortBy}`;
  const data = await request<QaQuestion[] | { items?: QaQuestion[]; questions?: QaQuestion[] }>(
    `/qa/questions?page=${page}&limit=${limit}&sort_by=${sortBy}${courseQuery}`,
    { referer: `${BASE_WEB_URL}/qa`, cacheKey: page === 1 ? key : undefined }
  );
  if (Array.isArray(data)) return data;
  return data.items || data.questions || [];
}

export async function fetchQaDetail(questionId: number): Promise<QaQuestion> {
  return request<QaQuestion>(`/qa/questions/${questionId}`, {
    referer: `${BASE_WEB_URL}/qa/${questionId}`,
    cacheKey: `qa_detail_${questionId}`,
  });
}

export async function fetchQaComments(questionId: number): Promise<QaComment[]> {
  try {
    const data = await request<QaComment[] | { items?: QaComment[]; comments?: QaComment[] }>(
      `/qa/${questionId}/comments`,
      { referer: `${BASE_WEB_URL}/qa/${questionId}` }
    );
    if (Array.isArray(data)) return data;
    return data.items || data.comments || [];
  } catch {
    return [];
  }
}

export async function getCachedBlogPosts(): Promise<BlogPost[] | null> {
  const cached = await getCachedJson<BlogPost[] | { items?: BlogPost[]; posts?: BlogPost[] }>(
    'blog_posts'
  );
  if (!cached) return null;
  if (Array.isArray(cached)) return cached;
  return cached.items || cached.posts || [];
}

export async function fetchBlogPosts(page = 1, limit = 30): Promise<BlogPost[]> {
  const data = await request<BlogPost[] | { items?: BlogPost[]; posts?: BlogPost[] }>(
    `/blog/posts?page=${page}&limit=${limit}`,
    { referer: `${BASE_WEB_URL}/blog`, cacheKey: page === 1 ? 'blog_posts' : undefined }
  );
  if (Array.isArray(data)) return data;
  return data.items || data.posts || [];
}

export async function fetchBlogPostBySlug(slug: string): Promise<BlogPost> {
  return request<BlogPost>(`/blog/posts/by-slug/${encodeURIComponent(slug)}`, {
    referer: `${BASE_WEB_URL}/blog/${slug}`,
    cacheKey: `blog_${slug}`,
  });
}
