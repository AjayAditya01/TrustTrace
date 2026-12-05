import { AlertCircle, RefreshCw } from 'lucide-react';
import { Button } from './Button';

interface ApiUnavailableBannerProps {
  endpoint?: string;
  message?: string;
  onRetry?: () => void;
  compact?: boolean;
}

export function ApiUnavailableBanner({
  endpoint,
  message,
  onRetry,
  compact = false,
}: ApiUnavailableBannerProps) {
  return (
    <div
      className={`border border-[#E6E6E0] bg-[#FFFFFF] rounded-[12px] ${
        compact ? 'p-4' : 'p-5'
      }`}
      role="status"
    >
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="h-8 w-8 rounded-[8px] bg-[#F6F1E7] text-[#856A40] flex items-center justify-center shrink-0 mt-0.5">
            <AlertCircle className="h-4 w-4" strokeWidth={1.5} />
          </div>
          <div>
            <p className="text-[13.5px] font-medium text-[#20221F]">
              Java backend endpoint unavailable
            </p>
            <p className="text-[13px] text-[#777A73] mt-0.5 leading-relaxed">
              {message ||
                'Unable to reach the Java Spring Boot REST API. TrustTrace does not fabricate metrics or prediction scores when backend services are offline.'}
            </p>
            {endpoint && (
              <p className="text-[12px] font-mono text-[#777A73] mt-1.5">
                Expected route: {endpoint}
              </p>
            )}
          </div>
        </div>
        {onRetry && (
          <Button variant="secondary" size="sm" onClick={onRetry} className="shrink-0">
            <RefreshCw className="h-3.5 w-3.5" strokeWidth={1.5} />
            Retry
          </Button>
        )}
      </div>
    </div>
  );
}
