interface LogoProps {
  variant?: 'dark' | 'light';
  showMark?: boolean;
  className?: string;
}

export function Logo({ variant = 'dark', showMark = true, className = '' }: LogoProps) {
  const ink = variant === 'light' ? '#F7F7F4' : '#20221F';
  const accent = variant === 'light' ? '#8A947A' : '#315B48';

  return (
    <span className={`inline-flex items-center gap-2.5 select-none ${className}`}>
      {showMark && (
        <svg
          width="20"
          height="20"
          viewBox="0 0 20 20"
          fill="none"
          aria-hidden="true"
          className="shrink-0"
        >
          <rect
            x="1.5"
            y="1.5"
            width="17"
            height="17"
            rx="4"
            stroke={ink}
            strokeWidth="1.4"
          />
          <path
            d="M5.5 10H14.5M10 5.5V14.5"
            stroke={ink}
            strokeWidth="1.2"
            strokeLinecap="round"
            opacity="0.35"
          />
          <circle cx="10" cy="10" r="2.25" fill={accent} />
        </svg>
      )}
      <span
        className="text-[15px] font-semibold tracking-[-0.02em]"
        style={{ color: ink }}
      >
        TrustTrace
      </span>
    </span>
  );
}
