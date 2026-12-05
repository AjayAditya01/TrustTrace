import { Navigate, useLocation } from 'react-router-dom';
import type { ReactNode } from 'react';
import { useAuth } from '@/context/AuthContext';
import { Modal } from '@/components/ui/Modal';
import { Button } from '@/components/ui/Button';

export function ProtectedRoute({ children }: { children: ReactNode }) {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return (
      <div className="min-h-screen bg-[#F7F7F4] flex items-center justify-center">
        <div className="text-center">
          <div className="h-5 w-5 border-2 border-[#315B48] border-t-transparent rounded-full animate-spin mx-auto mb-3" />
          <p className="text-[13px] text-[#777A73]">Verifying session with Java backend...</p>
        </div>
      </div>
    );
  }

  if (status === 'unauthenticated') {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (status === 'expired') {
    return (
      <>
        {children}
        <Modal
          open
          onClose={() => {
            window.location.href = '/login';
          }}
          title="Session expired"
          description="Your authentication session with the Java backend is no longer valid."
        >
          <p className="text-[13.5px] text-[#777A73] leading-relaxed mb-5">
            For security, access tokens expire after inactivity. Sign in again to resume monitoring and investigation workflows.
          </p>
          <div className="flex justify-end gap-2.5">
            <Button
              variant="primary"
              onClick={() => {
                window.location.href = '/login';
              }}
            >
              Return to sign in
            </Button>
          </div>
        </Modal>
      </>
    );
  }

  return <>{children}</>;
}
