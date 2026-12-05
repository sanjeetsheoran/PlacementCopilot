export interface FieldErrorDetail {
  field: string;
  message: string;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  traceId: string;
  fieldErrors: FieldErrorDetail[];
}

export interface EmailDispatchResult {
  deliveredViaExternalProvider: boolean;
  deliveryMode: string;
  devPreviewUrl: string | null;
}

export interface UserSummaryDto {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
  active: boolean;
  emailVerified: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserSummaryDto;
  emailVerificationDispatch: EmailDispatchResult | null;
}

export interface EmailActionResponse {
  message: string;
  deliveredViaExternalProvider: boolean;
  deliveryMode: string;
  devPreviewUrl: string | null;
}

export interface ApiMessageResponse {
  message: string;
  timestamp: string;
}

export type ExperienceLevel = 'FRESHER' | 'INTERN' | 'EXPERIENCED';

export interface StudentProfileDto {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  emailVerified: boolean;
  collegeName: string | null;
  degree: string | null;
  graduationYear: number | null;
  targetRole: string | null;
  experienceLevel: ExperienceLevel;
  dailyStudyMinutesTarget: number;
  timezone: string;
  githubUrl: string | null;
  linkedinUrl: string | null;
  bio: string | null;
  onboardingCompleted: boolean;
  updatedAt: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface DomainSummaryDto {
  id: string;
  slug: string;
  name: string;
  description: string;
  mandatory: boolean;
  defaultReadinessWeight: number;
  displayOrder: number;
  topicCount: number;
  totalWeight: number;
}

export interface EnrolledDomainDto {
  domainId: string;
  slug: string;
  name: string;
  description: string;
  mandatory: boolean;
  priorityWeight: number;
  readinessPercent: number;
  enrolledAt: string;
}

export interface OnboardingResponse {
  profile: StudentProfileDto;
  enrolledDomains: EnrolledDomainDto[];
}

export interface LearningResourceDto {
  id: string;
  subtopicId: string | null;
  title: string;
  resourceType: 'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES';
  url: string;
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  displayOrder: number;
}

export interface SyllabusSubtopicDto {
  id: string;
  title: string;
  description: string | null;
  displayOrder: number;
  estimatedMinutes: number;
}

export interface SyllabusTopicDto {
  id: string;
  slug: string;
  title: string;
  description: string | null;
  weight: number;
  estimatedHours: number;
  difficulty: string;
  displayOrder: number;
  core: boolean;
  prerequisiteTopicIds: string[];
  subtopics: SyllabusSubtopicDto[];
  resources: LearningResourceDto[];
}

export interface DomainSyllabusDto {
  domain: DomainSummaryDto;
  syllabusVersionId: string;
  syllabusVersionCode: string;
  syllabusVersionTitle: string;
  topics: SyllabusTopicDto[];
}

export interface PrerequisiteStatusDto {
  topicId: string;
  slug: string;
  title: string;
  completed: boolean;
}

export interface RoadmapSubtopicDto {
  id: string;
  title: string;
  description: string | null;
  displayOrder: number;
  estimatedMinutes: number;
  isCompleted: boolean;
  completedAt: string | null;
}

export interface DomainBadgeDto {
  domainId: string;
  name: string;
  slug: string;
  mandatory: boolean;
}

export type EligibilityStatus = 'COMPLETED' | 'UNLOCKED' | 'LOCKED';
export type TopicProgressStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';

export interface RoadmapQueueItemDto {
  topicId: string;
  slug: string;
  title: string;
  description: string | null;
  weight: number;
  estimatedHours: number;
  difficulty: string;
  displayOrder: number;
  core: boolean;
  eligibilityStatus: EligibilityStatus;
  progressStatus: TopicProgressStatus;
  currentFocus: boolean;
  completedSubtopics: number;
  totalSubtopics: number;
  blockingPrerequisites: PrerequisiteStatusDto[];
  allPrerequisites: PrerequisiteStatusDto[];
  lockExplanation: string | null;
  sharedDomainNames: string[];
  subtopics: RoadmapSubtopicDto[];
  resources: LearningResourceDto[];
  notes: string | null;
  completedAt: string | null;
  completionSource: string | null;
}

export interface TrackStudyQueueDto {
  domain: DomainSummaryDto;
  trackReadinessPercent: number;
  currentFocusTopicId: string | null;
  totalTopics: number;
  completedTopics: number;
  unlockedTopics: number;
  lockedTopics: number;
  queueItems: RoadmapQueueItemDto[];
}

export interface RoadmapTopicDetailDto {
  topicId: string;
  slug: string;
  title: string;
  description: string | null;
  weight: number;
  estimatedHours: number;
  difficulty: string;
  eligibilityStatus: EligibilityStatus;
  progressStatus: TopicProgressStatus;
  currentFocus: boolean;
  completedSubtopics: number;
  totalSubtopics: number;
  blockingPrerequisites: PrerequisiteStatusDto[];
  allPrerequisites: PrerequisiteStatusDto[];
  lockExplanation: string | null;
  enrolledDomainsContainingTopic: DomainBadgeDto[];
  subtopics: RoadmapSubtopicDto[];
  resources: LearningResourceDto[];
  notes: string | null;
  completedAt: string | null;
  completionSource: string | null;
}

export interface CompletedVaultTopicDto {
  topicId: string;
  slug: string;
  title: string;
  description: string | null;
  weight: number;
  difficulty: string;
  completionSource: string | null;
  completedAt: string | null;
  notes: string | null;
  domains: DomainBadgeDto[];
  subtopics: RoadmapSubtopicDto[];
  resources: LearningResourceDto[];
}

export interface RecommendedTopicDto {
  topicId: string;
  slug: string;
  title: string;
  weight: number;
  estimatedHours: number;
  difficulty: string;
  progressStatus: TopicProgressStatus;
  currentFocus: boolean;
  completedSubtopics: number;
  totalSubtopics: number;
  primaryDomainId: string;
  primaryDomainName: string;
  sharedDomainNames: string[];
}

export interface TrackReadinessDto {
  domainId: string;
  domainName: string;
  domainSlug: string;
  mandatory: boolean;
  priorityWeight: number;
  readinessPercent: number;
  completedWeight: number;
  totalWeight: number;
  completedTopics: number;
  totalTopics: number;
}

export interface ReadinessSummaryDto {
  overallReadinessPercent: number;
  totalUniqueWeight: number;
  completedUniqueWeight: number;
  uniqueTopicsCount: number;
  completedUniqueTopicsCount: number;
  disclaimer: string;
  tracks: TrackReadinessDto[];
}

export interface SubtopicToggleResponse {
  subtopicId: string;
  isCompleted: boolean;
  topicId: string;
  topicStatus: TopicProgressStatus;
  completionSource: string | null;
  completedSubtopicsCount: number;
  totalSubtopicsCount: number;
  readinessSnapshot: ReadinessSummaryDto;
}

export interface TopicToggleResponse {
  topicId: string;
  status: TopicProgressStatus;
  completionSource: string | null;
  affectedSubtopicIds: string[];
  readinessSnapshot: ReadinessSummaryDto;
}

export interface TopicNotesResponse {
  topicId: string;
  notes: string;
  updatedAt: string;
}

export interface AdminDomainDto {
  id: string;
  slug: string;
  name: string;
  description: string;
  mandatory: boolean;
  defaultReadinessWeight: number;
  displayOrder: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AdminSubtopicDto {
  id: string;
  topicId: string;
  title: string;
  description: string | null;
  displayOrder: number;
  estimatedMinutes: number;
  active: boolean;
}

export interface DomainTopicMappingDto {
  mappingId: string;
  domainId: string;
  domainName: string;
  domainSlug: string;
  topicId: string;
  topicTitle: string;
  topicSlug: string;
  syllabusVersionId: string;
  syllabusVersionCode: string;
  displayOrder: number;
  core: boolean;
}

export interface AdminTopicDto {
  id: string;
  slug: string;
  title: string;
  description: string | null;
  weight: number;
  estimatedHours: number;
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  active: boolean;
  subtopics: AdminSubtopicDto[];
  prerequisiteTopicIds: string[];
  domainMappings: DomainTopicMappingDto[];
}

export interface PrerequisiteEdgeDto {
  id: string;
  topicId: string;
  topicTitle: string;
  topicSlug: string;
  prerequisiteTopicId: string;
  prerequisiteTopicTitle: string;
  prerequisiteTopicSlug: string;
}

export interface AdminLearningResourceDto {
  id: string;
  topicId: string;
  subtopicId: string | null;
  title: string;
  resourceType: 'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES';
  url: string;
  difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  displayOrder: number;
  active: boolean;
}

export interface SyllabusVersionDto {
  id: string;
  versionCode: string;
  title: string;
  description: string | null;
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
  publishedAt: string | null;
  publishedBy: string | null;
  mappedTopicCount: number;
  createdAt: string;
}

export interface SyllabusValidationIssueDto {
  code: string;
  message: string;
  entityType: string;
  entityId: string | null;
  entityLabel: string | null;
}

export interface SyllabusValidationReportDto {
  syllabusVersionId: string;
  versionCode: string;
  valid: boolean;
  mappedDomainTopicCount: number;
  uniqueTopicCount: number;
  issues: SyllabusValidationIssueDto[];
}

export interface AuditLogDto {
  id: string;
  actorUserId: string | null;
  actorEmail: string;
  action: string;
  entityType: string;
  entityId: string | null;
  beforeState: string | null;
  afterState: string | null;
  ipAddress: string | null;
  createdAt: string;
}

export type GoalSlotType = 'CORE' | 'CUSTOM';
export type StudySessionMode = 'TIMER' | 'MANUAL';
export type StudySessionStatus = 'ACTIVE' | 'COMPLETED';

export interface DailyGoalDto {
  id: string;
  goalDate: string;
  slotType: GoalSlotType;
  slotNumber: number | null;
  title: string;
  domainId: string | null;
  domainName: string | null;
  topicId: string | null;
  topicTitle: string | null;
  targetMinutes: number | null;
  completed: boolean;
  completedAt: string | null;
  createdAt: string;
}

export interface DailyGoalsResponse {
  date: string;
  timezone: string;
  coreGoals: DailyGoalDto[];
  customGoals: DailyGoalDto[];
}

export interface StudySessionDto {
  id: string;
  sessionDate: string;
  mode: StudySessionMode;
  status: StudySessionStatus;
  startedAt: string;
  endedAt: string | null;
  durationMinutes: number;
  domainId: string | null;
  domainName: string | null;
  topicId: string | null;
  topicTitle: string | null;
  subtopicId: string | null;
  subtopicTitle: string | null;
  notes: string | null;
}

export interface StreakSummaryDto {
  currentStreak: number;
  longestStreak: number;
  studiedToday: boolean;
  todayMinutes: number;
  todayGoalsCompleted: number;
  todayDate: string;
  timezone: string;
}

export interface HeatmapDayDto {
  date: string;
  minutesStudied: number;
  goalsCompleted: number;
  streakCount: number;
  intensityLevel: number;
}

export interface WeeklySummaryDto {
  startDate: string;
  endDate: string;
  timezone: string;
  totalMinutes: number;
  totalGoalsCompleted: number;
  dailyAverageMinutes: number;
  activeDaysCount: number;
  days: HeatmapDayDto[];
}

// ==================== Phase 4: Gemini AI Hub ====================

export type AiSessionType = 'STUDY_ASSISTANT' | 'MOCK_INTERVIEW' | 'QUESTION_GENERATOR' | 'AI_MENTOR';
export type AiDifficulty = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
export type PracticeQuestionType = 'MCQ' | 'CONCEPTUAL' | 'CODING' | 'SCENARIO';

export interface AiSessionSummaryDto {
  id: string;
  sessionType: AiSessionType;
  domainId: string | null;
  domainName: string | null;
  topicId: string | null;
  topicTitle: string | null;
  title: string;
  status: string;
  createdAt: string;
  updatedAt: string;
}

export interface AiMessageDto {
  id: string;
  role: 'USER' | 'ASSISTANT' | 'SYSTEM';
  content: string;
  structuredPayloadJson: string | null;
  citations: string[];
  verifiedCitations?: RagCitationDto[];
  sequenceNumber: number;
  createdAt: string;
}

export interface RubricScoresDto {
  accuracy: number;
  completeness: number;
  clarity: number;
  depth: number;
}

export interface AiEvaluationDto {
  id: string;
  sessionId: string | null;
  topicId: string | null;
  topicTitle: string | null;
  evaluationType: string;
  questionText: string;
  userAnswer: string;
  overallScore: number;
  rubricScores: RubricScoresDto;
  strengths: string[];
  gaps: string[];
  idealAnswerOutline: string;
  followUpQuestion: string;
  modelUsed: string;
  createdAt: string;
}

export interface AiSessionDetailDto {
  session: AiSessionSummaryDto;
  messages: AiMessageDto[];
  evaluations: AiEvaluationDto[];
}

export interface StudyAssistantReplyDto {
  sessionId: string;
  messageId: string | null;
  answer: string;
  keyConcepts: string[];
  followUpSuggestions: string[];
  practicePrompt: string;
  citedSourceIds: string[];
  verifiedCitations?: RagCitationDto[];
  createdAt: string | null;
}

export interface MockInterviewSessionDto {
  session: AiSessionSummaryDto;
  difficulty: AiDifficulty;
  targetRole: string;
  totalQuestions: number;
  currentQuestionNumber: number;
  question: string;
  expectedFocusAreas: string[];
  hintsAvailable: string[];
}

export interface InterviewTurnHistoryItem {
  question: string;
  answer: string;
}

export interface MockInterviewTurnDto {
  sessionId: string;
  evaluation: AiEvaluationDto;
  nextQuestion: string | null;
  nextExpectedFocusAreas: string[];
  nextHints: string[];
  currentQuestionNumber: number;
  totalQuestions: number;
  sessionCompleted: boolean;
  summaryReport: {
    averageScore: number;
    questionsAnswered: number;
    summaryMessage: string;
    technicalDepthScore?: number;
    clarityScore?: number;
    edgeCaseHandlingScore?: number;
    actionableImprovements?: string[];
  } | null;
}

export interface GeneratedQuestionDto {
  id: string;
  type: PracticeQuestionType;
  prompt: string;
  options: string[];
  correctAnswer: string;
  explanation: string;
  hints: string[];
}

export interface GeneratedQuestionsDto {
  sessionId: string | null;
  topicId: string;
  topicTitle: string;
  difficulty: AiDifficulty;
  questions: GeneratedQuestionDto[];
  verifiedCitations?: RagCitationDto[];
}

export interface AiMentorBriefingDto {
  sessionId: string | null;
  summary: string;
  priorityActions: {
    title: string;
    reason: string;
    actionType: string;
  }[];
  weakTopics: {
    topicTitle: string;
    observation: string;
  }[];
  streakAdvice: string;
  interviewReadinessTips: string[];
  generatedAt: string;
}

export interface AiQuotaStatusDto {
  featureKey: string;
  modelName: string;
  enabled: boolean;
  dailyLimit: number;
  usedToday: number;
  remainingToday: number;
}

// ==================== Phase 5: Resume Storage, ATS & JD Matcher ====================

export interface ResumeSummaryDto {
  id: string;
  originalFilename: string;
  contentType: string;
  fileSizeBytes: number;
  primary: boolean;
  textLength: number;
  createdAt: string;
  updatedAt: string;
}

export interface SkillGapTopicMatchDto {
  skillGap: string;
  topicId: string;
  topicSlug: string;
  topicTitle: string;
  domainName: string;
}

export interface ResumeAnalysisDto {
  id: string;
  resumeId: string;
  targetRole: string | null;
  atsScore: number;
  overallScore: number;
  strengths: string[];
  weaknesses: string[];
  missingSections: string[];
  bulletImprovements: {
    original: string;
    improved: string;
    reason: string;
  }[];
  recommendedKeywords: string[];
  sectionFeedback: {
    section: string;
    score: number;
    feedback: string;
  }[];
  recommendedTopics?: ResumeJdMatchDto['recommendedTopics'];
  gapTopicMatches?: SkillGapTopicMatchDto[];
  modelUsed: string;
  createdAt: string;
}

export interface ResumeJdMatchDto {
  id: string;
  resumeId: string;
  targetRole: string | null;
  companyName: string | null;
  matchPercentage: number;
  overallScore: number;
  matchedSkills: string[];
  missingSkills: string[];
  tailoredBullets: {
    targetSection: string;
    suggestion: string;
  }[];
  recommendedTopics: {
    topicId: string;
    slug: string;
    title: string;
    domainName: string;
  }[];
  gapTopicMatches?: SkillGapTopicMatchDto[];
  actionPlan: string[];
  modelUsed: string;
  createdAt: string;
}

export interface ResumeAnalysisHistoryItemDto {
  id: string;
  resumeId: string;
  resumeFilename: string;
  analysisType: 'GENERAL_REVIEW' | 'JD_MATCH';
  targetRole: string | null;
  companyName: string | null;
  overallScore: number;
  matchPercentage: number | null;
  modelUsed: string;
  createdAt: string;
  atsAnalysis: ResumeAnalysisDto | null;
  jdMatch: ResumeJdMatchDto | null;
}

export interface ResumeDetailDto {
  summary: ResumeSummaryDto;
  extractedTextPreview: string;
  atsAnalyses: ResumeAnalysisDto[];
  jdMatches: ResumeJdMatchDto[];
}

// ==================== Phase 6: RAG Knowledge Base ====================

export interface RagCitationDto {
  sourceId: string;
  documentId: string;
  documentTitle: string;
  chunkIndex: number;
  snippet: string;
  similarity: number;
}

export interface KnowledgeDocumentDto {
  id: string;
  title: string;
  sourceType: 'PDF' | 'MARKDOWN' | 'SYLLABUS';
  sha256Checksum: string;
  domainId: string | null;
  domainName: string | null;
  topicId: string | null;
  topicTitle: string | null;
  chunkCount: number;
  status: string;
  duplicateSkipped: boolean;
  createdAt: string;
}

// ==================== Phase 7: Applications, Notifications & Analytics ====================

export type ApplicationStage =
  | 'WISHLIST'
  | 'APPLIED'
  | 'ONLINE_ASSESSMENT'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED';

export interface ApplicationSummaryDto {
  id: string;
  companyName: string;
  roleTitle: string;
  stage: ApplicationStage;
  domainId: string | null;
  domainName: string | null;
  resumeId: string | null;
  resumeFilename: string | null;
  jobUrl: string | null;
  location: string | null;
  ctcOrStipend: string | null;
  appliedDate: string | null;
  nextActionDate: string | null;
  notes: string | null;
  displayOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationEventDto {
  id: string;
  fromStage: ApplicationStage | null;
  toStage: ApplicationStage;
  note: string | null;
  createdAt: string;
}

export interface ApplicationDetailDto {
  application: ApplicationSummaryDto;
  events: ApplicationEventDto[];
}

export interface NotificationDto {
  id: string;
  type: string;
  title: string;
  message: string;
  actionUrl: string | null;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface NotificationFeedResponse {
  unreadCount: number;
  page: PageResponse<NotificationDto>;
}

export interface NotificationPreferencesDto {
  inAppEnabled: boolean;
  streakRemindersEnabled: boolean;
  milestoneAlertsEnabled: boolean;
  applicationRemindersEnabled: boolean;
  syllabusUpdatesEnabled: boolean;
}

export interface StudentDashboardOverviewDto {
  readiness: ReadinessSummaryDto;
  currentStreak: number;
  longestStreak: number;
  studiedToday: boolean;
  todayMinutes: number;
  todayCoreGoalsCompleted: number;
  todayCoreGoalsTotal: number;
  weeklyStudyMinutes: number;
  weeklyDailyAverageMinutes: number;
  weeklyActiveDays: number;
  totalResumes: number;
  latestAtsScore: number | null;
  latestMatchPercentage: number | null;
  totalAiEvaluations: number;
  averageEvaluationScore: number | null;
  unreadNotifications: number;
  applicationFunnel: Record<ApplicationStage, number>;
  totalApplications: number;
  nextRecommendedTopics: RecommendedTopicDto[];
}

export interface StudentActivityTrendDto {
  startDate: string;
  endDate: string;
  timezone: string;
  days: number;
  points: {
    date: string;
    studyMinutes: number;
    goalsCompleted: number;
    applicationsCreated: number;
  }[];
}

export interface AdminStudentSummaryDto {
  userId: string;
  fullName: string;
  email: string;
  active: boolean;
  emailVerified: boolean;
  lastLoginAt: string | null;
  createdAt: string;
  collegeName: string | null;
  targetRole: string | null;
  experienceLevel: string;
  overallReadinessPercent: number;
  currentStreak: number;
  longestStreak: number;
  enrolledDomainsCount: number;
  applicationsCount: number;
}

export interface AdminStudentDetailDto {
  userId: string;
  fullName: string;
  email: string;
  active: boolean;
  emailVerified: boolean;
  lastLoginAt: string | null;
  createdAt: string;
  collegeName: string | null;
  degree: string | null;
  graduationYear: number | null;
  targetRole: string | null;
  experienceLevel: string;
  dailyStudyMinutesTarget: number;
  timezone: string;
  overallReadinessPercent: number;
  tracks: TrackReadinessDto[];
  currentStreak: number;
  longestStreak: number;
  weeklyStudyMinutes: number;
  totalResumes: number;
  applicationFunnel: Record<string, number>;
}

export interface AiConfigDto {
  id: string;
  featureKey: string;
  modelName: string;
  fallbackModelName: string | null;
  temperature: number;
  maxOutputTokens: number;
  dailyUserLimit: number;
  systemPromptOverride: string | null;
  enabled: boolean;
  updatedBy: string | null;
  updatedAt: string;
}

export interface PlatformAnalyticsDto {
  totalStudents: number;
  activeStudents: number;
  verifiedStudents: number;
  studentsWithActiveStreak: number;
  totalDomains: number;
  totalTopics: number;
  totalSubtopics: number;
  publishedSyllabusVersions: number;
  totalResumes: number;
  averageAtsScore: number | null;
  totalApplications: number;
  applicationFunnel: Record<string, number>;
  totalAiRequests: number;
  failedOrLimitedAiRequests: number;
  aiErrorRatePercent: number;
  totalAiTokens: number;
  domainEnrollments: {
    domainId: string;
    domainName: string;
    mandatory: boolean;
    enrolledCount: number;
  }[];
  aiFeatureUsage: {
    featureKey: string;
    totalCalls: number;
    successCalls: number;
    errorOrLimitedCalls: number;
    totalTokens: number;
  }[];
}

export interface TopicBlueprintStepDto {
  phaseLabel: string;
  focusSubtopics: string[];
  actionableTasks: string[];
  estimatedDuration: string;
}

export interface TopicBlueprintQuestionDto {
  question: string;
  answerHint: string;
}

export interface TopicStudyBlueprintDto {
  topicId: string;
  topicTitle: string;
  overviewAndWhyItMatters: string | null;
  stepByStepPlan: TopicBlueprintStepDto[];
  mustKnowConcepts: string[];
  practiceAndMiniProject: string | null;
  topInterviewQuestions: TopicBlueprintQuestionDto[];
  citedSourceIds: string[];
  verifiedCitations: RagCitationDto[];
  modelUsed: string | null;
  userNotes?: string | null;
  generatedAt?: string | null;
  updatedAt?: string | null;
}
