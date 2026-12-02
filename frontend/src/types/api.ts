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
