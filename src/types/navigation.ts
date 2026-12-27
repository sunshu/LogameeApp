export type RootStackParamList = {
  Login: undefined;
  MainTabs: undefined;
  CourseDirectory: { courseId: number; title?: string };
  WebReader: {
    url: string;
    title?: string;
    isCourseLearning?: boolean;
    courseId?: number;
    lessonId?: number;
    courseTitle?: string;
    lessonTitle?: string;
  };
  QaDetail: { questionId: number; title?: string };
  BlogDetail: { slug: string; title?: string };
};

export type MainTabParamList = {
  CoursesTab: undefined;
  QaTab: undefined;
  BlogTab: undefined;
  ProfileTab: undefined;
};
