import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AuthLayout } from '@/layouts/AuthLayout';
import { authApi } from '@/features/auth/authApi';
import { useAuth } from '@/features/auth/AuthContext';
import { ApiClientError } from '@/lib/apiClient';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Alert } from '@/components/ui/alert';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const tokenParam = searchParams.get('token') ?? '';
  const { isAuthenticated, refreshCurrentUser } = useAuth();

  const [token, setToken] = useState(tokenParam);
  const [status, setStatus] = useState<'idle' | 'verifying' | 'success' | 'error'>(
    tokenParam ? 'verifying' : 'idle'
  );
  const [message, setMessage] = useState<string | null>(null);

  const runVerification = async (rawToken: string) => {
    if (!rawToken.trim()) {
      setStatus('error');
      setMessage('Verification token is required.');
      return;
    }
    setStatus('verifying');
    setMessage(null);
    try {
      const res = await authApi.verifyEmail(rawToken.trim());
      setStatus('success');
      setMessage(res.message);
      if (isAuthenticated) {
        await refreshCurrentUser().catch(() => undefined);
      }
    } catch (err) {
      setStatus('error');
      setMessage(
        err instanceof ApiClientError ? err.message : 'Email verification failed.'
      );
    }
  };

  useEffect(() => {
    if (tokenParam) {
      void runVerification(tokenParam);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tokenParam]);

  return (
    <AuthLayout>
      <Card>
        <CardHeader>
          <CardTitle>Email verification</CardTitle>
          <CardDescription>Confirm ownership of your email address.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          {status === 'verifying' && <Alert>Verifying your email token...</Alert>}
          {status === 'success' && <Alert variant="success">{message}</Alert>}
          {status === 'error' && <Alert variant="destructive">{message}</Alert>}

          {status !== 'success' && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                void runVerification(token);
              }}
              className="space-y-3"
            >
              <div className="space-y-1.5">
                <Label htmlFor="verifyToken">Verification token</Label>
                <Input
                  id="verifyToken"
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Paste verification token"
                />
              </div>
              <Button type="submit" className="w-full" disabled={status === 'verifying'}>
                Verify email
              </Button>
            </form>
          )}

          <div className="flex justify-center pt-1">
            <Button asChild variant="link" size="sm">
              <Link to={isAuthenticated ? '/app' : '/login'}>
                {isAuthenticated ? 'Return to workspace' : 'Go to sign in'}
              </Link>
            </Button>
          </div>
        </CardContent>
      </Card>
    </AuthLayout>
  );
}
