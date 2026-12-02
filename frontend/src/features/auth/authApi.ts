import { apiRequest } from '@/lib/apiClient';
import type {
  ApiMessageResponse,
  AuthResponse,
  EmailActionResponse,
  UserSummaryDto,
} from '@/types/api';

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
  collegeName?: string;
  degree?: string;
  graduationYear?: number | null;
  targetRole?: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export const authApi = {
  register(payload: RegisterPayload): Promise<AuthResponse> {
    return apiRequest<AuthResponse>('/auth/register', {
      method: 'POST',
      body: payload,
      skipAuthRefresh: true,
    });
  },

  login(payload: LoginPayload): Promise<AuthResponse> {
    return apiRequest<AuthResponse>('/auth/login', {
      method: 'POST',
      body: payload,
      skipAuthRefresh: true,
    });
  },

  logout(): Promise<void> {
    return apiRequest<void>('/auth/logout', {
      method: 'POST',
      skipAuthRefresh: true,
    });
  },

  me(): Promise<UserSummaryDto> {
    return apiRequest<UserSummaryDto>('/auth/me');
  },

  forgotPassword(email: string): Promise<EmailActionResponse> {
    return apiRequest<EmailActionResponse>('/auth/forgot-password', {
      method: 'POST',
      body: { email },
      skipAuthRefresh: true,
    });
  },

  resetPassword(token: string, newPassword: string): Promise<ApiMessageResponse> {
    return apiRequest<ApiMessageResponse>('/auth/reset-password', {
      method: 'POST',
      body: { token, newPassword },
      skipAuthRefresh: true,
    });
  },

  changePassword(currentPassword: string, newPassword: string): Promise<ApiMessageResponse> {
    return apiRequest<ApiMessageResponse>('/auth/change-password', {
      method: 'POST',
      body: { currentPassword, newPassword },
    });
  },

  verifyEmail(token: string): Promise<ApiMessageResponse> {
    return apiRequest<ApiMessageResponse>('/auth/verify-email', {
      method: 'POST',
      body: { token },
      skipAuthRefresh: true,
    });
  },

  resendVerification(): Promise<EmailActionResponse> {
    return apiRequest<EmailActionResponse>('/auth/resend-verification', {
      method: 'POST',
    });
  },
};
