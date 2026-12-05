import { z } from 'zod';

export const studyMessageSchema = z.object({
  message: z
    .string()
    .trim()
    .min(1, 'Enter a question to ask the Study Assistant')
    .max(4000, 'Message must not exceed 4000 characters'),
});

export type StudyMessageFormValues = z.infer<typeof studyMessageSchema>;

export const mockInterviewSetupSchema = z.object({
  domainId: z.string().min(1, 'Please select a domain'),
  topicId: z.string().optional(),
  difficulty: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']),
  targetRole: z.string().max(120, 'Target role must not exceed 120 characters').optional(),
  questionCount: z.coerce.number().int().min(3, 'Minimum 3 questions').max(10, 'Maximum 10 questions'),
});

export type MockInterviewSetupValues = z.infer<typeof mockInterviewSetupSchema>;

export const answerSubmissionSchema = z.object({
  userAnswer: z
    .string()
    .trim()
    .min(10, 'Answer must be at least 10 characters for accurate rubric evaluation')
    .max(8000, 'Answer must not exceed 8000 characters'),
});

export type AnswerSubmissionValues = z.infer<typeof answerSubmissionSchema>;

export const questionGeneratorSchema = z.object({
  topicId: z.string().min(1, 'Select a syllabus topic'),
  questionType: z.enum(['MCQ', 'CONCEPTUAL', 'CODING', 'SCENARIO']),
  difficulty: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']),
  count: z.coerce.number().int().min(1, 'Minimum 1 question').max(10, 'Maximum 10 questions'),
});

export type QuestionGeneratorValues = z.infer<typeof questionGeneratorSchema>;
