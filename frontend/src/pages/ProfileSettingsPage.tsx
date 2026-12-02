import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useAuth } from '@/features/auth/AuthContext';
import { authApi } from '@/features/auth/authApi';
import { changePasswordSchema, type ChangePasswordFormValues } from '@/features/auth/authSchemas';
import { profileApi, profileSchema, type ProfileFormValues } from '@/features/profile/profileApi';
import { ApiClientError } from '@/lib/apiClient';
import type { EmailActionResponse } from '@/types/api';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Select, Textarea } from '@/components/ui/form-controls';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export function ProfileSettingsPage() {
  const queryClient = useQueryClient();
  const { user, refreshCurrentUser } = useAuth();
  const [profileNotice, setProfileNotice] = useState<string | null>(null);
  const [profileError, setProfileError] = useState<string | null>(null);
  const [passwordNotice, setPasswordNotice] = useState<string | null>(null);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [verifyResend, setVerifyResend] = useState<EmailActionResponse | null>(null);

  const profileQuery = useQuery({
    queryKey: ['profile', 'me'],
    queryFn: profileApi.getMyProfile,
  });

  const profileForm = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      fullName: user?.fullName ?? '',
      collegeName: '',
      degree: '',
      graduationYear: '',
      targetRole: '',
      experienceLevel: 'FRESHER',
      dailyStudyMinutesTarget: 120,
      timezone: 'Asia/Kolkata',
      githubUrl: '',
      linkedinUrl: '',
      bio: '',
    },
  });

  useEffect(() => {
    if (profileQuery.data) {
      const p = profileQuery.data;
      profileForm.reset({
        fullName: p.fullName,
        collegeName: p.collegeName ?? '',
        degree: p.degree ?? '',
        graduationYear: p.graduationYear ?? '',
        targetRole: p.targetRole ?? '',
        experienceLevel: p.experienceLevel,
        dailyStudyMinutesTarget: p.dailyStudyMinutesTarget,
        timezone: p.timezone,
        githubUrl: p.githubUrl ?? '',
        linkedinUrl: p.linkedinUrl ?? '',
        bio: p.bio ?? '',
      });
    }
  }, [profileQuery.data, profileForm]);

  const updateProfileMutation = useMutation({
    mutationFn: (values: ProfileFormValues) =>
      profileApi.updateMyProfile({
        fullName: values.fullName,
        collegeName: values.collegeName ?? '',
        degree: values.degree ?? '',
        graduationYear:
          values.graduationYear === '' || values.graduationYear === undefined
            ? undefined
            : Number(values.graduationYear),
        targetRole: values.targetRole ?? '',
        experienceLevel: values.experienceLevel,
        dailyStudyMinutesTarget: Number(values.dailyStudyMinutesTarget),
        timezone: values.timezone,
        githubUrl: values.githubUrl ?? '',
        linkedinUrl: values.linkedinUrl ?? '',
        bio: values.bio ?? '',
      }),
    onSuccess: async (updated) => {
      queryClient.setQueryData(['profile', 'me'], updated);
      await refreshCurrentUser();
      setProfileError(null);
      setProfileNotice('Profile saved successfully.');
    },
    onError: (err) => {
      setProfileNotice(null);
      setProfileError(err instanceof ApiClientError ? err.message : 'Failed to update profile.');
    },
  });

  const passwordForm = useForm<ChangePasswordFormValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  });

  const onChangePassword = async (values: ChangePasswordFormValues) => {
    setPasswordNotice(null);
    setPasswordError(null);
    try {
      const res = await authApi.changePassword(values.currentPassword, values.newPassword);
      setPasswordNotice(res.message);
      passwordForm.reset();
    } catch (err) {
      setPasswordError(err instanceof ApiClientError ? err.message : 'Failed to change password.');
    }
  };

  const handleResendVerification = async () => {
    setVerifyResend(null);
    try {
      const res = await authApi.resendVerification();
      setVerifyResend(res);
    } catch (err) {
      setProfileError(
        err instanceof ApiClientError ? err.message : 'Unable to resend verification.'
      );
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Profile & Security</h1>
        <p className="text-sm text-muted-foreground">
          Manage your student profile, study preferences, email verification, and password.
        </p>
      </div>

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <CardTitle>Email Verification Status</CardTitle>
              <CardDescription>{user?.email}</CardDescription>
            </div>
            <Badge variant={user?.emailVerified ? 'success' : 'warning'}>
              {user?.emailVerified ? 'Verified' : 'Unverified'}
            </Badge>
          </div>
        </CardHeader>
        {!user?.emailVerified && (
          <CardContent className="space-y-3">
            <Button type="button" variant="outline" size="sm" onClick={handleResendVerification}>
              Generate verification link
            </Button>
            {verifyResend && (
              <Alert variant={verifyResend.deliveredViaExternalProvider ? 'success' : 'warning'}>
                <p>{verifyResend.message}</p>
                {verifyResend.devPreviewUrl && (
                  <Link
                    to={`/verify-email${verifyResend.devPreviewUrl.slice(verifyResend.devPreviewUrl.indexOf('?'))}`}
                    className="mt-2 inline-block text-xs font-semibold underline"
                  >
                    Open verification page
                  </Link>
                )}
              </Alert>
            )}
          </CardContent>
        )}
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Student Profile</CardTitle>
          <CardDescription>
            {profileQuery.isLoading ? 'Loading your profile...' : 'Update your academic and placement details.'}
          </CardDescription>
        </CardHeader>
        <CardContent>
          {profileQuery.isError && (
            <Alert variant="destructive" className="mb-4">
              {profileQuery.error instanceof ApiClientError
                ? profileQuery.error.message
                : 'Profile record not available for this account.'}
            </Alert>
          )}
          {profileNotice && <Alert variant="success" className="mb-4">{profileNotice}</Alert>}
          {profileError && <Alert variant="destructive" className="mb-4">{profileError}</Alert>}

          <form
            onSubmit={profileForm.handleSubmit((vals) => updateProfileMutation.mutate(vals))}
            className="space-y-4"
            noValidate
          >
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="fullName">Full name</Label>
                <Input id="fullName" {...profileForm.register('fullName')} />
                {profileForm.formState.errors.fullName && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.fullName.message}
                  </p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="targetRole">Target role</Label>
                <Input id="targetRole" placeholder="Software Engineer" {...profileForm.register('targetRole')} />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              <div className="space-y-1.5">
                <Label htmlFor="collegeName">College</Label>
                <Input id="collegeName" {...profileForm.register('collegeName')} />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="degree">Degree</Label>
                <Input id="degree" {...profileForm.register('degree')} />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="graduationYear">Graduation year</Label>
                <Input id="graduationYear" type="number" {...profileForm.register('graduationYear')} />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              <div className="space-y-1.5">
                <Label htmlFor="experienceLevel">Experience level</Label>
                <Select id="experienceLevel" {...profileForm.register('experienceLevel')}>
                  <option value="FRESHER">Fresher</option>
                  <option value="INTERN">Intern</option>
                  <option value="EXPERIENCED">Experienced</option>
                </Select>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="dailyStudyMinutesTarget">Daily target (minutes)</Label>
                <Input
                  id="dailyStudyMinutesTarget"
                  type="number"
                  {...profileForm.register('dailyStudyMinutesTarget')}
                />
                {profileForm.formState.errors.dailyStudyMinutesTarget && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.dailyStudyMinutesTarget.message}
                  </p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="timezone">Timezone (IANA)</Label>
                <Input id="timezone" {...profileForm.register('timezone')} />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="githubUrl">GitHub URL</Label>
                <Input id="githubUrl" placeholder="https://github.com/username" {...profileForm.register('githubUrl')} />
                {profileForm.formState.errors.githubUrl && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.githubUrl.message}
                  </p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="linkedinUrl">LinkedIn URL</Label>
                <Input id="linkedinUrl" placeholder="https://linkedin.com/in/username" {...profileForm.register('linkedinUrl')} />
                {profileForm.formState.errors.linkedinUrl && (
                  <p className="text-xs text-destructive">
                    {profileForm.formState.errors.linkedinUrl.message}
                  </p>
                )}
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="bio">Bio</Label>
              <Textarea id="bio" placeholder="Briefly summarize your preparation focus..." {...profileForm.register('bio')} />
            </div>

            <Button type="submit" disabled={updateProfileMutation.isPending || profileQuery.isLoading}>
              {updateProfileMutation.isPending ? 'Saving...' : 'Save profile'}
            </Button>
          </form>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Change Password</CardTitle>
          <CardDescription>
            Changing your password revokes existing refresh sessions across devices.
          </CardDescription>
        </CardHeader>
        <CardContent>
          {passwordNotice && <Alert variant="success" className="mb-4">{passwordNotice}</Alert>}
          {passwordError && <Alert variant="destructive" className="mb-4">{passwordError}</Alert>}

          <form onSubmit={passwordForm.handleSubmit(onChangePassword)} className="space-y-4" noValidate>
            <div className="space-y-1.5">
              <Label htmlFor="currentPassword">Current password</Label>
              <Input
                id="currentPassword"
                type="password"
                autoComplete="current-password"
                {...passwordForm.register('currentPassword')}
              />
              {passwordForm.formState.errors.currentPassword && (
                <p className="text-xs text-destructive">
                  {passwordForm.formState.errors.currentPassword.message}
                </p>
              )}
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="cpNewPassword">New password</Label>
                <Input
                  id="cpNewPassword"
                  type="password"
                  autoComplete="new-password"
                  {...passwordForm.register('newPassword')}
                />
                {passwordForm.formState.errors.newPassword && (
                  <p className="text-xs text-destructive">
                    {passwordForm.formState.errors.newPassword.message}
                  </p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="cpConfirmPassword">Confirm new password</Label>
                <Input
                  id="cpConfirmPassword"
                  type="password"
                  autoComplete="new-password"
                  {...passwordForm.register('confirmPassword')}
                />
                {passwordForm.formState.errors.confirmPassword && (
                  <p className="text-xs text-destructive">
                    {passwordForm.formState.errors.confirmPassword.message}
                  </p>
                )}
              </div>
            </div>

            <Button type="submit" variant="outline" disabled={passwordForm.formState.isSubmitting}>
              {passwordForm.formState.isSubmitting ? 'Updating...' : 'Update password'}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
