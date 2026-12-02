import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AuthLayout } from '@/layouts/AuthLayout';
import { authApi } from '@/features/auth/authApi';
import { useAuth } from '@/features/auth/AuthContext';
import { registerSchema, type RegisterFormValues } from '@/features/auth/authSchemas';
import { ApiClientError } from '@/lib/apiClient';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Alert } from '@/components/ui/alert';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export function RegisterPage() {
  const navigate = useNavigate();
  const { applyAuthResponse } = useAuth();
  const [serverError, setServerError] = useState<string | null>(null);
  const [devVerifyLink, setDevVerifyLink] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      fullName: '',
      email: '',
      password: '',
      confirmPassword: '',
      collegeName: '',
      degree: '',
      graduationYear: '',
      targetRole: '',
    },
  });

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null);
    setDevVerifyLink(null);
    try {
      const response = await authApi.register({
        fullName: values.fullName,
        email: values.email,
        password: values.password,
        collegeName: values.collegeName || undefined,
        degree: values.degree || undefined,
        graduationYear: values.graduationYear === '' || values.graduationYear === undefined
          ? undefined
          : Number(values.graduationYear),
        targetRole: values.targetRole || undefined,
      });
      applyAuthResponse(response);

      if (response.emailVerificationDispatch?.devPreviewUrl) {
        setDevVerifyLink(response.emailVerificationDispatch.devPreviewUrl);
      } else {
        navigate('/app', { replace: true });
      }
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError(err.message);
        err.fieldErrors.forEach((fe) => {
          if (fe.field in values) {
            setError(fe.field as keyof RegisterFormValues, { message: fe.message });
          }
        });
      } else {
        setServerError('Unable to reach the server. Please try again.');
      }
    }
  };

  if (devVerifyLink) {
    return (
      <AuthLayout>
        <Card>
          <CardHeader>
            <CardTitle>Account created</CardTitle>
            <CardDescription>
              Your student account is active. SMTP is in development log mode, so no external email
              was sent.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <Alert variant="warning">
              <p className="font-medium">Development verification preview</p>
              <p className="mt-1 break-all text-xs">{devVerifyLink}</p>
            </Alert>
            <div className="flex flex-col gap-2">
              <Button asChild>
                <Link
                  to={
                    devVerifyLink.includes('/verify-email')
                      ? `/verify-email${devVerifyLink.slice(devVerifyLink.indexOf('?'))}`
                      : '/verify-email'
                  }
                >
                  Verify email now
                </Link>
              </Button>
              <Button variant="outline" onClick={() => navigate('/app', { replace: true })}>
                Continue to workspace
              </Button>
            </div>
          </CardContent>
        </Card>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout>
      <Card>
        <CardHeader>
          <CardTitle>Create student account</CardTitle>
          <CardDescription>
            Start preparing with a structured placement workspace.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            {serverError && <Alert variant="destructive">{serverError}</Alert>}

            <div className="space-y-1.5">
              <Label htmlFor="fullName">Full name</Label>
              <Input id="fullName" placeholder="Aarav Sharma" {...register('fullName')} />
              {errors.fullName && (
                <p className="text-xs text-destructive">{errors.fullName.message}</p>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="email">Email</Label>
              <Input
                id="email"
                type="email"
                autoComplete="email"
                placeholder="you@college.edu"
                {...register('email')}
              />
              {errors.email && <p className="text-xs text-destructive">{errors.email.message}</p>}
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="password">Password</Label>
                <Input
                  id="password"
                  type="password"
                  autoComplete="new-password"
                  {...register('password')}
                />
                {errors.password && (
                  <p className="text-xs text-destructive">{errors.password.message}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="confirmPassword">Confirm password</Label>
                <Input
                  id="confirmPassword"
                  type="password"
                  autoComplete="new-password"
                  {...register('confirmPassword')}
                />
                {errors.confirmPassword && (
                  <p className="text-xs text-destructive">{errors.confirmPassword.message}</p>
                )}
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="collegeName">College (optional)</Label>
                <Input id="collegeName" placeholder="NIT / IIIT / University" {...register('collegeName')} />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="graduationYear">Graduation year (optional)</Label>
                <Input id="graduationYear" type="number" placeholder="2027" {...register('graduationYear')} />
                {errors.graduationYear && (
                  <p className="text-xs text-destructive">{errors.graduationYear.message}</p>
                )}
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="degree">Degree (optional)</Label>
                <Input id="degree" placeholder="B.Tech CSE" {...register('degree')} />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="targetRole">Target role (optional)</Label>
                <Input id="targetRole" placeholder="Java Backend Engineer" {...register('targetRole')} />
              </div>
            </div>

            <Button type="submit" className="w-full" disabled={isSubmitting}>
              {isSubmitting ? 'Creating account...' : 'Create account'}
            </Button>
          </form>

          <p className="mt-4 text-center text-sm text-muted-foreground">
            Already have an account?{' '}
            <Link to="/login" className="font-medium text-primary hover:underline">
              Sign in
            </Link>
          </p>
        </CardContent>
      </Card>
    </AuthLayout>
  );
}
