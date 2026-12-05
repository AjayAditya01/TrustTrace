import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { AlertCircle, ArrowLeft, ArrowRight, ShieldCheck } from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { Button } from '@/components/ui/Button';
import { useAuth, type MfaChallengePrompt } from '@/context/AuthContext';
import { ApiError, getApiBaseUrl } from '@/services/apiClient';

export function LoginPage() {
  const { login, verifyMfa, enterOfflinePreview } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = (location.state as { from?: string } | null)?.from || '/app/overview';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [mfaChallenge, setMfaChallenge] = useState<MfaChallengePrompt | null>(null);
  const [mfaCode, setMfaCode] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [backendUnavailable, setBackendUnavailable] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setBackendUnavailable(false);
    setSubmitting(true);

    try {
      const outcome = await login(email.trim(), password);
      if (outcome.status === 'MFA_REQUIRED') {
        setMfaChallenge(outcome);
        setMfaCode('');
        return;
      }
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        if (err.code === 'NETWORK_ERROR' || err.code === 'ENDPOINT_UNAVAILABLE') {
          setBackendUnavailable(true);
        }
      } else {
        setError('Unable to complete sign-in. Please verify your credentials.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleMfaSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!mfaChallenge) return;
    setError(null);
    setBackendUnavailable(false);
    setSubmitting(true);

    try {
      await verifyMfa(mfaChallenge.challengeId, mfaCode.trim());
      navigate(redirectTo, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        if (err.status === 401 && err.message.toLowerCase().includes('expired')) {
          setMfaChallenge(null);
          setMfaCode('');
        }
      } else {
        setError('Unable to verify your multi-factor code.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResetToPassword = () => {
    setMfaChallenge(null);
    setMfaCode('');
    setError(null);
  };

  const handleInspectShell = () => {
    enterOfflinePreview();
    navigate(redirectTo, { replace: true });
  };

  return (
    <div className="min-h-screen bg-[#F7F7F4] flex flex-col justify-between px-6 py-8">
      <div className="max-w-[1120px] w-full mx-auto flex items-center justify-between">
        <Link to="/" className="focus-visible:outline-none">
          <Logo variant="dark" />
        </Link>
        <Link
          to="/register"
          className="text-[13.5px] font-medium text-[#5B5E57] hover:text-[#20221F] transition-colors"
        >
          Create account
        </Link>
      </div>

      <motion.main
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
        className="w-full max-w-[420px] mx-auto my-12"
      >
        <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[16px] p-8 shadow-[0_6px_20px_rgba(32,34,31,0.03)]">
          <p className="text-[12px] font-mono text-[#777A73] mb-2">Security Console</p>
          <h1 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F]">
            Sign in to TrustTrace
          </h1>
          <p className="text-[13.5px] text-[#777A73] mt-1.5 leading-relaxed">
            Authenticate through your Java Spring Boot identity session to access monitoring and investigation tools.
          </p>

          {error && (
            <div className="mt-5 p-3.5 rounded-[10px] border border-[#E6E6E0] bg-[#F6ECEA] text-[#8B3A32] text-[13px] flex items-start gap-2.5">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" strokeWidth={1.5} />
              <div className="space-y-1">
                <p>{error}</p>
                {backendUnavailable && (
                  <p className="text-[12px] text-[#777A73] font-mono">
                    Target API: {getApiBaseUrl()}/auth/login
                  </p>
                )}
              </div>
            </div>
          )}

          {mfaChallenge ? (
            <form onSubmit={handleMfaSubmit} className="mt-6 space-y-4">
              <div className="p-3.5 rounded-[10px] border border-[#E6E6E0] bg-[#FAF9F6] text-[13px] text-[#20221F] flex items-start gap-2.5">
                <ShieldCheck className="h-4 w-4 text-[#315B48] shrink-0 mt-0.5" strokeWidth={1.5} />
                <div className="space-y-1">
                  <p className="font-medium">Multi-factor verification required</p>
                  <p className="text-[12.5px] text-[#5B5E57] leading-relaxed">
                    {mfaChallenge.message ||
                      'Additional verification is required after consecutive failed login attempts.'}
                  </p>
                  <p className="text-[11.5px] font-mono text-[#777A73]">
                    Challenge ID: {mfaChallenge.challengeId} · Enter the 6-digit verification code sent to your email.
                  </p>
                </div>
              </div>

              <div>
                <label htmlFor="login-mfa-code" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                  6-digit verification code
                </label>
                <input
                  id="login-mfa-code"
                  type="text"
                  inputMode="numeric"
                  pattern="[0-9]{6}"
                  maxLength={6}
                  required
                  autoFocus
                  autoComplete="one-time-code"
                  value={mfaCode}
                  onChange={(e) => setMfaCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="000000"
                  className="w-full h-11 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[18px] font-mono tracking-[0.25em] text-center text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
                />
              </div>

              <Button
                type="submit"
                variant="primary"
                size="lg"
                disabled={submitting || mfaCode.length !== 6}
                className="w-full mt-2"
              >
                {submitting ? 'Verifying code...' : 'Verify and sign in'}
                {!submitting && <ArrowRight className="h-4 w-4" strokeWidth={1.5} />}
              </Button>

              <button
                type="button"
                onClick={handleResetToPassword}
                className="w-full inline-flex items-center justify-center gap-1.5 text-[13px] font-medium text-[#5B5E57] hover:text-[#20221F] transition-colors cursor-pointer pt-1"
              >
                <ArrowLeft className="h-3.5 w-3.5" strokeWidth={1.5} />
                Back to password sign-in
              </button>
            </form>
          ) : (
            <form onSubmit={handleSubmit} className="mt-6 space-y-4">
              <div>
                <label htmlFor="login-email" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                  Work email
                </label>
                <input
                  id="login-email"
                  type="email"
                  required
                  autoComplete="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="analyst@organization.com"
                  className="w-full h-10 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[14px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
                />
              </div>

              <div>
                <label htmlFor="login-password" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                  Password
                </label>
                <input
                  id="login-password"
                  type="password"
                  required
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter password"
                  className="w-full h-10 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[14px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
                />
              </div>

              <Button type="submit" variant="primary" size="lg" disabled={submitting} className="w-full mt-2">
                {submitting ? 'Authenticating...' : 'Sign in'}
                {!submitting && <ArrowRight className="h-4 w-4" strokeWidth={1.5} />}
              </Button>
            </form>
          )}

          <div className="mt-6 pt-5 border-t border-[#E6E6E0]">
            <p className="text-[12.5px] text-[#777A73] leading-relaxed">
              Java Spring Boot backend not running locally yet? Inspect the workspace layout with live empty and API-unavailable states.
            </p>
            <button
              type="button"
              onClick={handleInspectShell}
              className="mt-2.5 text-[13px] font-medium text-[#315B48] hover:text-[#264839] transition-colors cursor-pointer"
            >
              Inspect unconnected application shell →
            </button>
          </div>
        </div>
      </motion.main>

      <div className="max-w-[1120px] w-full mx-auto text-center text-[12px] text-[#777A73]">
        Frontend communicates exclusively with Java Spring Boot REST APIs ({getApiBaseUrl()}).
      </div>
    </div>
  );
}
