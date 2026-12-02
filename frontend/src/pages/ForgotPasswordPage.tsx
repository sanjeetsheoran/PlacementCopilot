import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { AuthLayout } from '@/layouts/AuthLayout';
import { authApi } from '@/features/auth/authApi';
import { forgotPasswordSchema, type ForgotPasswordFormValues } from '@/features/auth/authSchemas';
import { ApiClientError } from '@/lib/apiClient';
import type { EmailActionResponse } from '@/types/api';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Alert } from '@/components/ui/alert';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export function ForgotPasswordPage() {
  const [serverError, setServerError] = useState<string | null>(null);
  const [result, setResult] = useState<EmailActionResponse | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  });

  const onSubmit = async (values: ForgotPasswordFormValues) => {
    setServerError(null);
    setResult(null);
    try {
      const response = await authApi.forgotPassword(values.email);
      setResult(response);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError(err.message);
      } else {
        setServerError('Unable to reach the server. Please try again.');
      }
    }
  };

  return (
    <AuthLayout>
      <Card>
        <CardHeader>
          <CardTitle>Forgot password</CardTitle>
          <CardDescription>
            Enter your account email to initiate password recovery.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {serverError && <Alert variant="destructive">{serverError}</Alert>}

          {result && (
            <Alert variant={result.deliveredViaExternalProvider ? 'success' : 'warning'}>
              <p>{result.message}</p>
              <p className="mt-1 text-xs opacity-80">Delivery mode: {result.deliveryMode}</p>
              {result.devPreviewUrl && (
                <div className="mt-2 space-y-1">
                  <p className="break-all text-xs">{result.devPreviewUrl}</p>
                  <Link
                    to={`/reset-password${result.devPreviewUrl.slice(result.devPreviewUrl.indexOf('?'))}`}
                    className="inline-block text-xs font-semibold underline"
                  >
                    Open reset password page with token
                  </Link>
                </div>
              )}
            </Alert>
          )}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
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

            <Button type="submit" className="w-full" disabled={isSubmitting}>
              {isSubmitting ? 'Submitting...' : 'Request password reset'}
            </Button>
          </form>

          <p className="text-center text-sm text-muted-foreground">
            Remembered your password?{' '}
            <Link to="/login" className="font-medium text-primary hover:underline">
              Back to sign in
            </Link>
          </p>
        </CardContent>
      </Card>
    </AuthLayout>
  );
}
