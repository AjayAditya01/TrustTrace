import { useState } from 'react';
import { Link } from 'react-router-dom';
import { motion, AnimatePresence } from 'framer-motion';
import {
  Activity,
  ArrowRight,
  Check,
  Database,
  FileSearch,
  GitBranch,
  Layers,
  Menu,
  ShieldCheck,
  Sliders,
  X,
} from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { Button } from '@/components/ui/Button';
import { IdentityCorrelationVisual } from '@/components/landing/IdentityCorrelationVisual';

const CAPABILITIES = [
  {
    icon: FileSearch,
    title: 'Identity event monitoring',
    description:
      'Capture and audit logins, password resets, recovery updates, and profile modifications with device and geographic context.',
  },
  {
    icon: GitBranch,
    title: 'Temporal pattern analysis',
    description:
      'Evaluate each event against 24-hour, 72-hour, and 7-day rolling account history to distinguish isolated anomalies from account takeover sequences.',
  },
  {
    icon: Activity,
    title: 'Dual-level risk assessment',
    description:
      'Separate event-level Random Forest scoring from account-level aggregation so analysts see both immediate triggers and cumulative account posture.',
  },
  {
    icon: Sliders,
    title: 'Controlled simulation lab',
    description:
      'Test realistic attack sequences—from credential stuffing to recovery hijacking—through the live Java-to-Python evaluation pipeline.',
  },
];

const WORKFLOW_STEPS = [
  {
    step: '01',
    title: 'Identity telemetry ingestion',
    description:
      'Authentication and account-change events enter through the Java Spring Boot gateway with device posture, IP risk, MFA outcome, and velocity signals.',
  },
  {
    step: '02',
    title: 'Historical window enrichment',
    description:
      'Prior account events and prior model scores are assembled strictly prior to the current timestamp, preventing future-leakage and preserving temporal integrity.',
  },
  {
    step: '03',
    title: 'ML scoring and incident triage',
    description:
      'The Temporal Random Forest computes an uncalibrated event score and updates account-level threshold status for structured analyst review.',
  },
];

const STACK_GROUPS = [
  {
    layer: 'Presentation layer',
    items: ['React & TypeScript', 'Vite build toolchain', 'Tailwind CSS design system', 'Framer Motion & Recharts'],
  },
  {
    layer: 'Application & orchestration',
    items: ['Java Spring Boot REST API', 'Session & role authorization', 'Event history persistence', 'Incident workflow engine'],
  },
  {
    layer: 'Behavioural ML service',
    items: ['Python FastAPI scoring engine', 'Temporal Random Forest (v3.1.0)', 'CERT Isolation Forest', '19-feature live preprocessor'],
  },
];

export function LandingPage() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  return (
    <div className="min-h-screen bg-[#F7F7F4] text-[#20221F]">
      {/* Navigation */}
      <header className="sticky top-0 z-40 bg-[#F7F7F4]/92 backdrop-blur-sm border-b border-[#E6E6E0]">
        <div className="max-w-[1200px] mx-auto px-6 h-16 flex items-center justify-between">
          <Link to="/" className="focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#315B48]/40 rounded-[6px]">
            <Logo variant="dark" />
          </Link>

          <nav className="hidden md:flex items-center gap-8 text-[13.5px] text-[#5B5E57]">
            <a href="#product" className="hover:text-[#20221F] transition-colors">
              Product
            </a>
            <a href="#features" className="hover:text-[#20221F] transition-colors">
              Features
            </a>
            <a href="#technology" className="hover:text-[#20221F] transition-colors">
              Technology
            </a>
            <a href="#about" className="hover:text-[#20221F] transition-colors">
              About
            </a>
          </nav>

          <div className="hidden md:flex items-center gap-4">
            <Link
              to="/login"
              className="text-[13.5px] font-medium text-[#5B5E57] hover:text-[#20221F] transition-colors px-2 py-1"
            >
              Login
            </Link>
            <Link to="/register">
              <Button variant="primary" size="md">
                Get Started
              </Button>
            </Link>
          </div>

          <button
            type="button"
            onClick={() => setMobileMenuOpen((v) => !v)}
            aria-label="Toggle navigation menu"
            className="md:hidden h-9 w-9 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] flex items-center justify-center text-[#20221F]"
          >
            {mobileMenuOpen ? (
              <X className="h-4 w-4" strokeWidth={1.5} />
            ) : (
              <Menu className="h-4 w-4" strokeWidth={1.5} />
            )}
          </button>
        </div>

        <AnimatePresence>
          {mobileMenuOpen && (
            <motion.div
              initial={{ opacity: 0, y: -6 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -6 }}
              transition={{ duration: 0.18 }}
              className="md:hidden border-t border-[#E6E6E0] bg-[#FFFFFF] px-6 py-4 space-y-3"
            >
              <div className="flex flex-col gap-2.5 text-[14px] text-[#20221F]">
                <a href="#product" onClick={() => setMobileMenuOpen(false)} className="py-1">
                  Product
                </a>
                <a href="#features" onClick={() => setMobileMenuOpen(false)} className="py-1">
                  Features
                </a>
                <a href="#technology" onClick={() => setMobileMenuOpen(false)} className="py-1">
                  Technology
                </a>
                <a href="#about" onClick={() => setMobileMenuOpen(false)} className="py-1">
                  About
                </a>
              </div>
              <div className="pt-3 border-t border-[#E6E6E0] flex items-center gap-3">
                <Link to="/login" className="flex-1">
                  <Button variant="secondary" className="w-full">
                    Login
                  </Button>
                </Link>
                <Link to="/register" className="flex-1">
                  <Button variant="primary" className="w-full">
                    Get Started
                  </Button>
                </Link>
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </header>

      {/* Editorial Hero */}
      <section className="pt-16 pb-20 md:pt-24 md:pb-28 border-b border-[#E6E6E0]">
        <div className="max-w-[1200px] mx-auto px-6 grid grid-cols-1 lg:grid-cols-12 gap-12 lg:gap-14 items-center">
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.36, ease: [0.22, 1, 0.36, 1] }}
            className="lg:col-span-6"
          >
            <p className="text-[12px] font-mono text-[#315B48] tracking-[0.04em] uppercase mb-5">
              Digital Identity Fraud Detection
            </p>
            <h1 className="text-[36px] sm:text-[46px] lg:text-[52px] font-medium tracking-[-0.03em] leading-[1.08] text-[#20221F]">
              Security begins with understanding behaviour.
            </h1>
            <p className="mt-6 text-[16px] sm:text-[17px] leading-[1.65] text-[#5B5E57] max-w-[540px]">
              TrustTrace analyses digital identity activity using machine learning and behavioural patterns to identify potentially suspicious account activity.
            </p>

            <div className="mt-8 flex flex-wrap items-center gap-5">
              <Link to="/register">
                <Button variant="primary" size="lg">
                  Get Started
                  <ArrowRight className="h-4 w-4" strokeWidth={1.5} />
                </Button>
              </Link>
              <a
                href="#product"
                className="inline-flex items-center gap-2 text-[14px] font-medium text-[#20221F] hover:text-[#315B48] transition-colors py-2"
              >
                Explore the platform
                <ArrowRight className="h-3.5 w-3.5" strokeWidth={1.5} />
              </a>
            </div>

            <div className="mt-12 pt-8 border-t border-[#E6E6E0] grid grid-cols-3 gap-6 max-w-[480px]">
              <div>
                <p className="text-[22px] font-medium tabular-nums text-[#20221F]">19</p>
                <p className="text-[12.5px] text-[#777A73] mt-0.5">Behavioural features</p>
              </div>
              <div>
                <p className="text-[22px] font-medium tabular-nums text-[#20221F]">3 windows</p>
                <p className="text-[12.5px] text-[#777A73] mt-0.5">24h, 72h &amp; 7d context</p>
              </div>
              <div>
                <p className="text-[22px] font-medium tabular-nums text-[#20221F]">Dual</p>
                <p className="text-[12.5px] text-[#777A73] mt-0.5">Event &amp; account risk</p>
              </div>
            </div>
          </motion.div>

          <motion.div
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.4, delay: 0.08, ease: [0.22, 1, 0.36, 1] }}
            className="lg:col-span-6"
          >
            <IdentityCorrelationVisual />
          </motion.div>
        </div>
      </section>

      {/* Product Overview */}
      <section id="product" className="py-20 md:py-28 border-b border-[#E6E6E0]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-12 items-start">
            <div className="lg:col-span-5">
              <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
                Product overview
              </p>
              <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18] text-[#20221F]">
                Built to read sequences, not isolated clicks.
              </h2>
            </div>
            <div className="lg:col-span-7 space-y-5 text-[15.5px] leading-[1.7] text-[#5B5E57]">
              <p>
                Account compromise rarely happens in a single request. A credential check from an unfamiliar network is followed by a password reset, a recovery contact edit, and a profile change.
              </p>
              <p>
                TrustTrace models identity activity as a temporal sequence. Each incoming event is enriched with strictly prior account history before being scored by a Temporal Random Forest model and aggregated against the account&apos;s configured risk threshold.
              </p>
            </div>
          </div>

          <div className="mt-14 grid grid-cols-1 md:grid-cols-3 gap-6">
            <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px] p-6">
              <p className="text-[12px] font-mono text-[#777A73] mb-3">01 · Event scoring</p>
              <h3 className="text-[16px] font-medium text-[#20221F] mb-2">
                Granular per-event evaluation
              </h3>
              <p className="text-[13.5px] leading-relaxed text-[#777A73]">
                Assesses device trust, IP risk, geographic velocity, MFA status, and event type for every authentication or account change.
              </p>
            </div>

            <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px] p-6">
              <p className="text-[12px] font-mono text-[#777A73] mb-3">02 · Account posture</p>
              <h3 className="text-[16px] font-medium text-[#20221F] mb-2">
                Threshold-governed escalation
              </h3>
              <p className="text-[13.5px] leading-relaxed text-[#777A73]">
                Aggregates current and historical event scores using maximum observed risk and evaluates against validation-selected thresholds.
              </p>
            </div>

            <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px] p-6">
              <p className="text-[12px] font-mono text-[#777A73] mb-3">03 · Analyst clarity</p>
              <h3 className="text-[16px] font-medium text-[#20221F] mb-2">
                Transparent signal attribution
              </h3>
              <p className="text-[13.5px] leading-relaxed text-[#777A73]">
                Surfaces the exact observed signals and rolling historical counts behind every assessment, without black-box speculation.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Core Capabilities */}
      <section id="features" className="py-20 md:py-28 border-b border-[#E6E6E0] bg-[#FFFFFF]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="max-w-[620px] mb-14">
            <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
              Core capabilities
            </p>
            <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18] text-[#20221F]">
              Everything required for identity threat triage in one calm workspace.
            </h2>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {CAPABILITIES.map((cap) => {
              const Icon = cap.icon;
              return (
                <div
                  key={cap.title}
                  className="bg-[#F7F7F4] border border-[#E6E6E0] rounded-[12px] p-7"
                >
                  <div className="h-9 w-9 rounded-[8px] bg-[#FFFFFF] border border-[#E6E6E0] flex items-center justify-center text-[#315B48] mb-5">
                    <Icon className="h-4 w-4" strokeWidth={1.5} />
                  </div>
                  <h3 className="text-[16px] font-medium text-[#20221F] mb-2">
                    {cap.title}
                  </h3>
                  <p className="text-[14px] leading-[1.65] text-[#5B5E57]">
                    {cap.description}
                  </p>
                </div>
              );
            })}
          </div>
        </div>
      </section>

      {/* How It Works */}
      <section className="py-20 md:py-28 border-b border-[#E6E6E0]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="max-w-[580px] mb-14">
            <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
              How it works
            </p>
            <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18] text-[#20221F]">
              Deterministic orchestration between Java services and Python inference.
            </h2>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
            {WORKFLOW_STEPS.map((item) => (
              <div key={item.step} className="border-t border-[#D5D5CD] pt-6">
                <span className="text-[12px] font-mono text-[#315B48]">{item.step}</span>
                <h3 className="text-[16px] font-medium text-[#20221F] mt-3 mb-2.5">
                  {item.title}
                </h3>
                <p className="text-[14px] leading-[1.65] text-[#5B5E57]">
                  {item.description}
                </p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Machine Learning Architecture (Dark contrast section) */}
      <section className="py-20 md:py-28 bg-[#20231F] text-[#F7F7F4]">
        <div className="max-w-[1200px] mx-auto px-6 grid grid-cols-1 lg:grid-cols-12 gap-12 items-start">
          <div className="lg:col-span-5">
            <p className="text-[12px] font-mono text-[#8A947A] uppercase tracking-[0.04em] mb-3">
              Machine learning architecture
            </p>
            <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18]">
              Engineered for temporal fidelity and honest risk scoring.
            </h2>
            <p className="mt-5 text-[14.5px] leading-[1.7] text-[#A1A69C]">
              Trained with strict account-level stratification to prevent identity leakage across train, validation, and holdout test splits. Scores represent uncalibrated Random Forest class-1 risk assessments—not calibrated fraud probabilities.
            </p>
          </div>

          <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="border border-white/10 bg-[#272B26] rounded-[12px] p-5">
              <p className="text-[12px] font-mono text-[#8A947A] mb-2">Primary identity model</p>
              <p className="text-[16px] font-medium text-[#F7F7F4]">
                Temporal Random Forest
              </p>
              <p className="text-[13px] text-[#A1A69C] mt-2 leading-relaxed">
                300-estimator balanced classifier (v3.1.0) combining 12 live event signals with 7 rolling temporal history features.
              </p>
            </div>

            <div className="border border-white/10 bg-[#272B26] rounded-[12px] p-5">
              <p className="text-[12px] font-mono text-[#8A947A] mb-2">Behavioural baseline</p>
              <p className="text-[16px] font-medium text-[#F7F7F4]">
                CERT Isolation Forest
              </p>
              <p className="text-[13px] text-[#A1A69C] mt-2 leading-relaxed">
                Unsupervised anomaly scoring over file activity ratios, after-hours patterns, and unique endpoint counts.
              </p>
            </div>

            <div className="border border-white/10 bg-[#272B26] rounded-[12px] p-5 sm:col-span-2">
              <div className="flex flex-wrap items-center justify-between gap-4 pb-3 mb-3 border-b border-white/10">
                <span className="text-[13px] font-medium text-[#F7F7F4]">
                  Temporal feature vector (19 dimensions)
                </span>
                <span className="text-[12px] font-mono text-[#A58A60]">
                  Validation threshold: 0.60
                </span>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-y-2 gap-x-4 text-[12px] font-mono text-[#C6C9C1]">
                <span>hour</span>
                <span>is_new_device</span>
                <span>is_new_country</span>
                <span>ip_risk_score</span>
                <span>device_trust_score</span>
                <span>geo_velocity_kmh</span>
                <span>mfa_success</span>
                <span>days_since_last_login</span>
                <span>failed_attempts_24h</span>
                <span>failed_attempts_72h</span>
                <span>recovery_changes_7d</span>
                <span>password_resets_7d</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Security Monitoring Preview */}
      <section className="py-20 md:py-28 border-b border-[#E6E6E0]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="flex flex-col md:flex-row md:items-end justify-between gap-6 mb-12">
            <div className="max-w-[580px]">
              <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
                Security monitoring
              </p>
              <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18] text-[#20221F]">
                Designed for high-focus investigation without visual fatigue.
              </h2>
            </div>
            <Link to="/login">
              <Button variant="secondary" size="md">
                Open security console
                <ArrowRight className="h-3.5 w-3.5" strokeWidth={1.5} />
              </Button>
            </Link>
          </div>

          {/* Architectural Console Frame */}
          <div className="border border-[#E6E6E0] rounded-[16px] bg-[#FFFFFF] overflow-hidden shadow-[0_12px_32px_rgba(32,34,31,0.04)]">
            <div className="grid grid-cols-1 md:grid-cols-12">
              <div className="md:col-span-3 bg-[#20231F] text-[#F7F7F4] p-5 border-b md:border-b-0 md:border-r border-[#E6E6E0]">
                <Logo variant="light" className="mb-6" />
                <div className="space-y-1 text-[13px]">
                  {[
                    'Overview',
                    'Identity Monitoring',
                    'Threat Detection',
                    'Activity',
                    'Incidents',
                    'Simulation Lab',
                    'Devices',
                    'Settings',
                  ].map((item, idx) => (
                    <div
                      key={item}
                      className={`px-3 py-2 rounded-[8px] ${
                        idx === 2
                          ? 'bg-[#2A2E28] text-[#F7F7F4] font-medium'
                          : 'text-[#A1A69C]'
                      }`}
                    >
                      {item}
                    </div>
                  ))}
                </div>
              </div>

              <div className="md:col-span-9 bg-[#F7F7F4] p-6 sm:p-8">
                <div className="flex flex-wrap items-center justify-between gap-4 pb-5 border-b border-[#E6E6E0]">
                  <div>
                    <p className="text-[12px] text-[#777A73]">Threat Detection · Schema preview</p>
                    <p className="text-[18px] font-medium text-[#20221F] mt-0.5">
                      Event vs. Account Risk Inspection
                    </p>
                  </div>
                  <span className="text-[12px] font-mono px-2.5 py-1 rounded-[6px] bg-[#FFFFFF] border border-[#E6E6E0] text-[#5B5E57]">
                    Java Spring Boot → ML Engine
                  </span>
                </div>

                <div className="mt-6 grid grid-cols-1 sm:grid-cols-3 gap-4">
                  <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[10px] p-4">
                    <p className="text-[12px] text-[#777A73]">Event score field</p>
                    <p className="text-[15px] font-mono font-medium text-[#20221F] mt-1">
                      event_model_score
                    </p>
                    <p className="text-[12px] text-[#777A73] mt-1">Uncalibrated 0.00–1.00</p>
                  </div>
                  <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[10px] p-4">
                    <p className="text-[12px] text-[#777A73]">Account score field</p>
                    <p className="text-[15px] font-mono font-medium text-[#20221F] mt-1">
                      account_risk_score
                    </p>
                    <p className="text-[12px] text-[#777A73] mt-1">Max over supplied scores</p>
                  </div>
                  <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[10px] p-4">
                    <p className="text-[12px] text-[#777A73]">Threshold gate</p>
                    <p className="text-[15px] font-mono font-medium text-[#315B48] mt-1">
                      account_threshold
                    </p>
                    <p className="text-[12px] text-[#777A73] mt-1">Configured by ML bundle</p>
                  </div>
                </div>

                <div className="mt-4 bg-[#FFFFFF] border border-[#E6E6E0] rounded-[10px] p-4">
                  <p className="text-[12.5px] font-medium text-[#20221F] mb-2">
                    Live telemetry policy
                  </p>
                  <p className="text-[13px] text-[#777A73] leading-relaxed">
                    Every score, alert, and incident shown inside the authenticated console is fetched exclusively from Java Spring Boot REST endpoints. No client-side heuristics or placeholder predictions are ever generated.
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Technology Stack */}
      <section id="technology" className="py-20 md:py-28 border-b border-[#E6E6E0] bg-[#FFFFFF]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="max-w-[580px] mb-14">
            <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
              Technology stack
            </p>
            <h2 className="text-[28px] sm:text-[32px] font-medium tracking-[-0.025em] leading-[1.18] text-[#20221F]">
              Clean separation of concerns across three layers.
            </h2>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
            {STACK_GROUPS.map((group, idx) => {
              const Icon = idx === 0 ? Layers : idx === 1 ? Database : ShieldCheck;
              return (
                <div
                  key={group.layer}
                  className="border border-[#E6E6E0] rounded-[12px] p-6 bg-[#F7F7F4]"
                >
                  <div className="flex items-center gap-2.5 mb-5">
                    <Icon className="h-4 w-4 text-[#315B48]" strokeWidth={1.5} />
                    <h3 className="text-[15px] font-medium text-[#20221F]">{group.layer}</h3>
                  </div>
                  <ul className="space-y-2.5">
                    {group.items.map((item) => (
                      <li
                        key={item}
                        className="flex items-center gap-2.5 text-[13.5px] text-[#5B5E57]"
                      >
                        <Check className="h-3.5 w-3.5 text-[#315B48] shrink-0" strokeWidth={1.75} />
                        <span>{item}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              );
            })}
          </div>
        </div>
      </section>

      {/* About / Closing */}
      <section id="about" className="py-20 md:py-24">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[16px] p-8 sm:p-12 flex flex-col lg:flex-row lg:items-center justify-between gap-8">
            <div className="max-w-[600px]">
              <p className="text-[12px] font-mono text-[#777A73] uppercase tracking-[0.04em] mb-3">
                About TrustTrace
              </p>
              <h2 className="text-[24px] sm:text-[28px] font-medium tracking-[-0.02em] text-[#20221F]">
                Built as a disciplined identity security workbench.
              </h2>
              <p className="mt-3 text-[14.5px] leading-[1.65] text-[#5B5E57]">
                TrustTrace combines Java Spring Boot enterprise API orchestration with temporal machine learning evaluation so security teams can inspect behavioural drift, triage incidents, and simulate attack sequences with clarity.
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-3 shrink-0">
              <Link to="/login">
                <Button variant="secondary" size="lg">
                  Sign in
                </Button>
              </Link>
              <Link to="/register">
                <Button variant="primary" size="lg">
                  Get Started
                  <ArrowRight className="h-4 w-4" strokeWidth={1.5} />
                </Button>
              </Link>
            </div>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-[#E6E6E0] py-10 bg-[#F7F7F4]">
        <div className="max-w-[1200px] mx-auto px-6 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6">
          <div>
            <Logo variant="dark" />
            <p className="text-[12.5px] text-[#777A73] mt-2">
              Digital identity fraud pattern detection platform.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-6 text-[13px] text-[#5B5E57]">
            <a href="#product" className="hover:text-[#20221F] transition-colors">
              Product
            </a>
            <a href="#features" className="hover:text-[#20221F] transition-colors">
              Features
            </a>
            <a href="#technology" className="hover:text-[#20221F] transition-colors">
              Technology
            </a>
            <Link to="/login" className="hover:text-[#20221F] transition-colors">
              Console login
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
