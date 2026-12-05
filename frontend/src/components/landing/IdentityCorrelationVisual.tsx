import { useState } from 'react';
import { motion } from 'framer-motion';

interface SignalNode {
  id: string;
  label: string;
  sublabel: string;
  metricLabel: string;
  metricValue: string;
  x: number;
  y: number;
  accent?: 'forest' | 'bronze' | 'neutral';
}

const NODES: SignalNode[] = [
  {
    id: 'device',
    label: 'Device posture',
    sublabel: 'is_new_device · device_trust_score',
    metricLabel: 'Signal weight',
    metricValue: 'Device continuity & hardware trust',
    x: 92,
    y: 78,
    accent: 'forest',
  },
  {
    id: 'velocity',
    label: 'Geolocation velocity',
    sublabel: 'is_new_country · geo_velocity_kmh',
    metricLabel: 'Signal weight',
    metricValue: 'Cross-border travel feasibility',
    x: 412,
    y: 78,
    accent: 'bronze',
  },
  {
    id: 'temporal',
    label: 'Sliding history',
    sublabel: '24h · 72h · 7d event windows',
    metricLabel: 'Context depth',
    metricValue: '7 rolling historical features',
    x: 92,
    y: 282,
    accent: 'neutral',
  },
  {
    id: 'auth',
    label: 'Authentication trail',
    sublabel: 'mfa_success · failed_login_attempts',
    metricLabel: 'Verification',
    metricValue: 'Challenge & retry cadence',
    x: 412,
    y: 282,
    accent: 'forest',
  },
];

export function IdentityCorrelationVisual() {
  const [activeId, setActiveId] = useState<string>('device');
  const activeNode = NODES.find((n) => n.id === activeId) ?? NODES[0];

  return (
    <div className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[16px] overflow-hidden">
      {/* Header strip */}
      <div className="flex items-center justify-between px-5 py-3.5 border-b border-[#E6E6E0] bg-[#FAF9F6]">
        <div className="flex items-center gap-2">
          <span className="h-2 w-2 rounded-full bg-[#315B48]" />
          <span className="text-[12.5px] font-medium text-[#20221F]">
            Identity signal correlation graph
          </span>
        </div>
        <span className="text-[11.5px] font-mono text-[#777A73]">
          19-feature schema · v3.1.0
        </span>
      </div>

      {/* Architectural SVG Diagram */}
      <div className="relative px-4 pt-5 pb-3 bg-[#FFFFFF]">
        <svg
          viewBox="0 0 504 360"
          className="w-full h-auto block"
          role="img"
          aria-label="Identity correlation diagram linking account entity to device, velocity, history, and authentication signals"
        >
          {/* Subtle Swiss baseline grid */}
          <defs>
            <pattern id="tt-grid" width="28" height="28" patternUnits="userSpaceOnUse">
              <path
                d="M 28 0 L 0 0 0 28"
                fill="none"
                stroke="#F0F0EC"
                strokeWidth="1"
              />
            </pattern>
          </defs>
          <rect width="504" height="360" fill="url(#tt-grid)" />

          {/* Outer correlation ring */}
          <circle
            cx="252"
            cy="180"
            r="116"
            fill="none"
            stroke="#E6E6E0"
            strokeWidth="1"
            strokeDasharray="3 4"
          />
          <circle
            cx="252"
            cy="180"
            r="62"
            fill="none"
            stroke="#E6E6E0"
            strokeWidth="1"
          />

          {/* Connector lines from anchor (252,180) to signal nodes */}
          {NODES.map((node) => {
            const isActive = node.id === activeId;
            const strokeColor =
              isActive && node.accent === 'bronze'
                ? '#A58A60'
                : isActive
                ? '#315B48'
                : '#D5D5CD';

            return (
              <g key={node.id}>
                <motion.line
                  x1="252"
                  y1="180"
                  x2={node.x}
                  y2={node.y}
                  stroke={strokeColor}
                  strokeWidth={isActive ? 1.6 : 1}
                  initial={false}
                  animate={{ opacity: isActive ? 1 : 0.7 }}
                  transition={{ duration: 0.25 }}
                />
                {/* Midpoint measurement tick */}
                <circle
                  cx={(252 + node.x) / 2}
                  cy={(180 + node.y) / 2}
                  r={isActive ? 3.5 : 2.5}
                  fill={isActive ? strokeColor : '#FFFFFF'}
                  stroke={strokeColor}
                  strokeWidth="1.2"
                />
              </g>
            );
          })}

          {/* Central Account Node */}
          <g>
            <rect
              x="194"
              y="148"
              width="116"
              height="64"
              rx="10"
              fill="#20231F"
            />
            <text
              x="252"
              y="174"
              textAnchor="middle"
              fill="#F7F7F4"
              fontSize="12"
              fontWeight="500"
              fontFamily="Inter, sans-serif"
            >
              Account entity
            </text>
            <text
              x="252"
              y="193"
              textAnchor="middle"
              fill="#A1A69C"
              fontSize="10.5"
              fontFamily="JetBrains Mono, monospace"
            >
              max(event_scores)
            </text>
          </g>

          {/* Interactive Signal Nodes */}
          {NODES.map((node) => {
            const isActive = node.id === activeId;
            const dotColor =
              node.accent === 'bronze'
                ? '#A58A60'
                : node.accent === 'forest'
                ? '#315B48'
                : '#777A73';
            const boxWidth = 164;
            const boxHeight = 56;
            const boxX = node.x - boxWidth / 2;
            const boxY = node.y - boxHeight / 2;

            return (
              <g
                key={node.id}
                onClick={() => setActiveId(node.id)}
                onMouseEnter={() => setActiveId(node.id)}
                className="cursor-pointer"
              >
                <rect
                  x={boxX}
                  y={boxY}
                  width={boxWidth}
                  height={boxHeight}
                  rx="9"
                  fill={isActive ? '#FAF9F6' : '#FFFFFF'}
                  stroke={isActive ? '#20221F' : '#E6E6E0'}
                  strokeWidth={isActive ? 1.4 : 1}
                />
                <circle cx={boxX + 16} cy={boxY + 20} r="3" fill={dotColor} />
                <text
                  x={boxX + 26}
                  y={boxY + 24}
                  fill="#20221F"
                  fontSize="12"
                  fontWeight="500"
                  fontFamily="Inter, sans-serif"
                >
                  {node.label}
                </text>
                <text
                  x={boxX + 16}
                  y={boxY + 41}
                  fill="#777A73"
                  fontSize="9.8"
                  fontFamily="JetBrains Mono, monospace"
                >
                  {node.sublabel}
                </text>
              </g>
            );
          })}
        </svg>
      </div>

      {/* Inspection footer */}
      <div className="px-5 py-3.5 border-t border-[#E6E6E0] bg-[#FAF9F6] flex flex-col sm:flex-row sm:items-center justify-between gap-2">
        <div>
          <p className="text-[12px] text-[#777A73]">{activeNode.metricLabel}</p>
          <p className="text-[13px] font-medium text-[#20221F]">{activeNode.metricValue}</p>
        </div>
        <div className="text-left sm:text-right">
          <p className="text-[12px] text-[#777A73]">Evaluation pipeline</p>
          <p className="text-[12.5px] font-mono text-[#315B48]">
            Event score → Account threshold
          </p>
        </div>
      </div>
    </div>
  );
}
