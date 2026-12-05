import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { AlertCircle, ArrowRight } from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { Button } from '@/components/ui/Button';
import { useAuth } from '@/context/AuthContext';
import { ApiError, getApiBaseUrl } from '@/services/apiClient';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [fullName, setFullName] = useState('');
  const [organization, setOrganization] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);

    try {
      await register({
        fullName: fullName.trim(),
        organization: organization.trim() || undefined,
        email: email.trim(),
        password,
      });
      navigate('/app/overview', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError('Unable to create account.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#F7F7F4] flex flex-col justify-between px-6 py-8">
      <div className="max-w-[1120px] w-full mx-auto flex items-center justify-between">
        <Link to="/" className="focus-visible:outline-none">
          <Logo variant="dark" />
        </Link>
        <Link
          to="/login"
          className="text-[13.5px] font-medium text-[#5B5E57] hover:text-[#20221F] transition-colors"
        >
          Sign in
        </Link>
      </div>

      <motion.main
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
        className="w-full max-w-[440px] mx-auto my-10"
      >
        <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[16px] p-8 shadow-[0_6px_20px_rgba(32,34,31,0.03)]">
          <p className="text-[12px] font-mono text-[#777A73] mb-2">Workspace Provisioning</p>
          <h1 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F]">
            Get started with TrustTrace
          </h1>
          <p className="text-[13.5px] text-[#777A73] mt-1.5 leading-relaxed">
            Register an operator account through the Java Spring Boot authentication service.
          </p>

          {error && (
            <div className="mt-5 p-3.5 rounded-[10px] border border-[#E6E6E0] bg-[#F6ECEA] text-[#8B3A32] text-[13px] flex items-start gap-2.5">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" strokeWidth={1.5} />
              <p>{error}</p>
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-6 space-y-4">
            <div>
              <label htmlFor="reg-name" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                Full name
              </label>
              <input
                id="reg-name"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Aarav Kulkarni"
                className="w-full h-10 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[14px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
              />
            </div>

            <div>
              <label htmlFor="reg-org" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                Organization <span className="text-[#777A73] font-normal">(optional)</span>
              </label>
              <input
                id="reg-org"
                type="text"
                value={organization}
                onChange={(e) => setOrganization(e.target.value)}
                placeholder="Security Operations"
                className="w-full h-10 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[14px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
              />
            </div>

            <div>
              <label htmlFor="reg-email" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                Work email
              </label>
              <input
                id="reg-email"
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
              <label htmlFor="reg-password" className="block text-[13px] font-medium text-[#20221F] mb-1.5">
                Password
              </label>
              <input
                id="reg-password"
                type="password"
                required
                minLength={8}
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Minimum 8 characters"
                className="w-full h-10 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[14px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:border-[#315B48]"
              />
            </div>

            <Button type="submit" variant="primary" size="lg" disabled={submitting} className="w-full mt-2">
              {submitting ? 'Creating account...' : 'Create account'}
              {!submitting && <ArrowRight className="h-4 w-4" strokeWidth={1.5} />}
            </Button>
          </form>
        </div>
      </motion.main>

      <div className="max-w-[1120px] w-full mx-auto text-center text-[12px] text-[#777A73]">
        Registration endpoint: <span className="font-mono">{getApiBaseUrl()}/auth/register</span>
      </div>
    </div>
  );
}
