import React from "react";
import {
  AbsoluteFill,
  Sequence,
  spring,
  useCurrentFrame,
  useVideoConfig,
} from "remotion";

const FONT =
  'Inter, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif';

const COLORS = {
  deep: "#04231D",
  deep2: "#073B2F",
  accent: "#10B981",
  accentLight: "#A7F3D0",
  mint: "#34D399",
  ink: "#0B2E26",
  muted: "#527066",
  bgLight: "#F2F7F5",
  card: "#FFFFFF",
};

/** Cruz de farmacia dentro de un cuadrado redondeado, construida solo con divs. */
const LogoCross: React.FC<{ size: number }> = ({ size }) => {
  const bar = Math.round(size * 0.22);
  const arm = Math.round(size * 0.58);
  const radius = Math.max(2, Math.round(bar * 0.22));
  return (
    <div
      style={{
        width: size,
        height: size,
        borderRadius: size * 0.28,
        background: "#FFFFFF",
        boxShadow: "0 24px 60px rgba(0,0,0,0.35)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        position: "relative",
        flexShrink: 0,
      }}
    >
      <div
        style={{
          position: "absolute",
          width: arm,
          height: bar,
          borderRadius: radius,
          background: COLORS.accent,
        }}
      />
      <div
        style={{
          position: "absolute",
          width: bar,
          height: arm,
          borderRadius: radius,
          background: COLORS.accent,
        }}
      />
    </div>
  );
};

const Glow: React.FC<{ top: number; left: number; size: number; color: string }> = ({
  top,
  left,
  size,
  color,
}) => (
  <div
    style={{
      position: "absolute",
      top,
      left,
      width: size,
      height: size,
      borderRadius: "50%",
      background: color,
      filter: "blur(120px)",
      opacity: 0.5,
    }}
  />
);

/* ---------------- Escena 1: Intro ---------------- */
const SceneIntro: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const logoScale = spring({
    frame,
    fps,
    config: { damping: 12, stiffness: 90 },
  });
  const barWidth = spring({
    frame: frame - 30,
    fps,
    config: { damping: 200 },
  });
  const subOpacity = spring({ frame: frame - 38, fps, config: { damping: 200 } });

  return (
    <AbsoluteFill
      style={{
        background: `linear-gradient(140deg, ${COLORS.deep} 0%, ${COLORS.deep2} 70%, #0A4A3A 100%)`,
        fontFamily: FONT,
        alignItems: "center",
        justifyContent: "center",
      }}
    >
      <Glow top={-200} left={-160} size={560} color="#0E7A5C" />
      <Glow top={520} left={1420} size={620} color="#065F46" />
      <div
        style={{
          transform: `scale(${logoScale})`,
          display: "flex",
        }}
      >
        <LogoCross size={168} />
      </div>
      <div
        style={{
          marginTop: 48,
          display: "flex",
          color: "#FFFFFF",
          fontSize: 132,
          fontWeight: 800,
          letterSpacing: 8,
          lineHeight: 1,
        }}
      >
        {"FARMADON".split("").map((letter, i) => {
          const s = spring({
            frame: frame - 10 - i * 4,
            fps,
            config: { damping: 16, stiffness: 110 },
          });
          return (
            <span
              key={i}
              style={{
                display: "inline-block",
                transform: `translateY(${(1 - s) * 60}px) scale(${s})`,
                opacity: s,
              }}
            >
              {letter}
            </span>
          );
        })}
      </div>
      <div
        style={{
          marginTop: 30,
          width: 180 * barWidth,
          height: 8,
          borderRadius: 4,
          background: COLORS.mint,
        }}
      />
      <div
        style={{
          marginTop: 30,
          color: COLORS.accentLight,
          fontSize: 46,
          fontWeight: 600,
          letterSpacing: 1,
          opacity: subOpacity,
          transform: `translateY(${(1 - subOpacity) * 24}px)`,
        }}
      >
        Tu farmacia, siempre en orden
      </div>
    </AbsoluteFill>
  );
};

/* ---------------- Escena 2: Beneficios ---------------- */
const BenefitCard: React.FC<{
  delay: number;
  title: string;
  description: string;
  icon: React.ReactNode;
}> = ({ delay, title, description, icon }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const s = spring({
    frame: frame - delay,
    fps,
    config: { damping: 18, stiffness: 90 },
  });
  return (
    <div
      style={{
        width: 500,
        height: 420,
        borderRadius: 40,
        background: COLORS.card,
        boxShadow: "0 24px 60px rgba(4,35,29,0.10)",
        padding: "52px 44px",
        display: "flex",
        flexDirection: "column",
        alignItems: "flex-start",
        opacity: s,
        transform: `translateY(${(1 - s) * 70}px) scale(${0.92 + s * 0.08})`,
      }}
    >
      <div
        style={{
          width: 96,
          height: 96,
          borderRadius: 28,
          background: "#E6F7F0",
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          flexShrink: 0,
        }}
      >
        {icon}
      </div>
      <div
        style={{
          marginTop: 34,
          fontSize: 42,
          fontWeight: 800,
          color: COLORS.ink,
          lineHeight: 1.15,
        }}
      >
        {title}
      </div>
      <div
        style={{
          marginTop: 16,
          fontSize: 27,
          lineHeight: 1.45,
          color: COLORS.muted,
          fontWeight: 500,
        }}
      >
        {description}
      </div>
    </div>
  );
};

const SceneBenefits: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const title = spring({ frame, fps, config: { damping: 200 } });

  const boxIcon = (
    <div style={{ display: "flex", flexDirection: "column", gap: 6 }}>
      <div style={{ width: 46, height: 16, borderRadius: 4, background: COLORS.accent }} />
      <div style={{ width: 36, height: 16, borderRadius: 4, background: COLORS.mint }} />
      <div style={{ width: 46, height: 16, borderRadius: 4, background: COLORS.accent }} />
    </div>
  );
  const moneyIcon = (
    <div
      style={{
        fontSize: 58,
        fontWeight: 800,
        color: COLORS.accent,
        lineHeight: 1,
      }}
    >
      $
    </div>
  );
  const chartIcon = (
    <div style={{ display: "flex", alignItems: "flex-end", gap: 8, height: 52 }}>
      {[22, 38, 30, 52].map((h, i) => (
        <div
          key={i}
          style={{ width: 14, height: h, borderRadius: 4, background: COLORS.accent }}
        />
      ))}
    </div>
  );

  return (
    <AbsoluteFill
      style={{
        background: COLORS.bgLight,
        fontFamily: FONT,
        alignItems: "center",
        justifyContent: "center",
      }}
    >
      <div
        style={{
          opacity: title,
          transform: `translateY(${(1 - title) * 36}px)`,
          fontSize: 74,
          fontWeight: 800,
          color: COLORS.ink,
          letterSpacing: -1,
          marginBottom: 64,
          textAlign: "center",
          padding: "0 120px",
          lineHeight: 1.15,
        }}
      >
        Todo tu negocio en un solo lugar
      </div>
      <div style={{ display: "flex", gap: 40 }}>
        <BenefitCard
          delay={14}
          title="Inventario controlado"
          description="Stock por sede y por lote, con alertas antes de que falte un producto."
          icon={boxIcon}
        />
        <BenefitCard
          delay={28}
          title="Ventas en segundos"
          description="Cobra rápido en mostrador, sin vueltas ni cálculos manuales."
          icon={moneyIcon}
        />
        <BenefitCard
          delay={42}
          title="Caja siempre clara"
          description="Cada movimiento queda registrado. Tu dinero, bajo control."
          icon={chartIcon}
        />
      </div>
    </AbsoluteFill>
  );
};

/* ---------------- Escena 3: Tablet + panel ---------------- */
const SceneTablet: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const textIn = spring({ frame, fps, config: { damping: 200 } });
  const tabletIn = spring({
    frame: frame - 12,
    fps,
    config: { damping: 20, stiffness: 80 },
  });

  const bullets = [
    "Stock por sede y por lote",
    "Ventas y caja al día",
    "Reportes en tiempo real",
  ];

  const barHeights = [120, 180, 150, 230, 200, 270, 240];

  return (
    <AbsoluteFill
      style={{
        background: `linear-gradient(135deg, ${COLORS.deep} 0%, ${COLORS.deep2} 100%)`,
        fontFamily: FONT,
        flexDirection: "row",
        alignItems: "center",
        padding: "0 130px",
        gap: 90,
      }}
    >
      <Glow top={-180} left={1250} size={560} color="#0E7A5C" />
      <div
        style={{
          width: 680,
          opacity: textIn,
          transform: `translateX(${(1 - textIn) * -60}px)`,
        }}
      >
        <div
          style={{
            fontSize: 76,
            fontWeight: 800,
            color: "#FFFFFF",
            lineHeight: 1.12,
            letterSpacing: -1,
          }}
        >
          Control en tiempo real, desde tu tablet
        </div>
        <div style={{ marginTop: 44, display: "flex", flexDirection: "column", gap: 26 }}>
          {bullets.map((b, i) => {
            const s = spring({
              frame: frame - 16 - i * 12,
              fps,
              config: { damping: 200 },
            });
            return (
              <div
                key={b}
                style={{
                  display: "flex",
                  alignItems: "center",
                  gap: 20,
                  opacity: s,
                  transform: `translateY(${(1 - s) * 24}px)`,
                }}
              >
                <div
                  style={{
                    width: 44,
                    height: 44,
                    borderRadius: "50%",
                    background: COLORS.accent,
                    color: "#FFFFFF",
                    display: "flex",
                    alignItems: "center",
                    justifyContent: "center",
                    fontSize: 26,
                    fontWeight: 800,
                    flexShrink: 0,
                  }}
                >
                  ✓
                </div>
                <div style={{ fontSize: 34, color: COLORS.accentLight, fontWeight: 600 }}>
                  {b}
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div
        style={{
          opacity: tabletIn,
          transform: `translateX(${(1 - tabletIn) * 120}px) rotate(-1deg)`,
          width: 880,
          height: 580,
          borderRadius: 36,
          background: "#0F1722",
          padding: 18,
          boxShadow: "0 40px 100px rgba(0,0,0,0.45)",
          flexShrink: 0,
        }}
      >
        <div
          style={{
            width: "100%",
            height: "100%",
            borderRadius: 24,
            background: "#FFFFFF",
            padding: "36px 40px",
            display: "flex",
            flexDirection: "column",
          }}
        >
          <div style={{ display: "flex", alignItems: "center", gap: 16 }}>
            <LogoCross size={44} />
            <div style={{ fontSize: 30, fontWeight: 800, color: COLORS.ink }}>
              Panel Farmadon
            </div>
          </div>

          <div style={{ display: "flex", gap: 20, marginTop: 34 }}>
            {[
              { label: "Ventas hoy", value: "+24%" },
              { label: "Stock bajo", value: "8" },
              { label: "Caja", value: "Al día" },
            ].map((kpi) => (
              <div
                key={kpi.label}
                style={{
                  flex: 1,
                  borderRadius: 20,
                  background: "#EFFAF5",
                  padding: "22px 24px",
                }}
              >
                <div style={{ fontSize: 21, color: COLORS.muted, fontWeight: 600 }}>
                  {kpi.label}
                </div>
                <div
                  style={{
                    fontSize: 36,
                    fontWeight: 800,
                    color: COLORS.accent,
                    marginTop: 6,
                  }}
                >
                  {kpi.value}
                </div>
              </div>
            ))}
          </div>

          <div
            style={{
              marginTop: 36,
              flex: 1,
              display: "flex",
              alignItems: "flex-end",
              gap: 22,
              padding: "0 10px",
              borderBottom: "4px solid #E5EFEA",
            }}
          >
            {barHeights.map((h, i) => {
              const s = spring({
                frame: frame - 34 - i * 7,
                fps,
                config: { damping: 22, stiffness: 70 },
              });
              return (
                <div
                  key={i}
                  style={{
                    flex: 1,
                    height: h * s,
                    borderRadius: "12px 12px 0 0",
                    background:
                      i === barHeights.length - 1 ? COLORS.mint : COLORS.accent,
                    opacity: 0.55 + s * 0.45,
                  }}
                />
              );
            })}
          </div>
        </div>
      </div>
    </AbsoluteFill>
  );
};

/* ---------------- Escena 4: Cierre / CTA ---------------- */
const SceneCTA: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const logo = spring({ frame, fps, config: { damping: 13, stiffness: 90 } });
  const title = spring({ frame: frame - 12, fps, config: { damping: 200 } });
  const sub = spring({ frame: frame - 26, fps, config: { damping: 200 } });
  const button = spring({
    frame: frame - 40,
    fps,
    config: { damping: 12, stiffness: 110 },
  });

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(circle at 50% 35%, #0B5C46 0%, ${COLORS.deep} 70%)`,
        fontFamily: FONT,
        alignItems: "center",
        justifyContent: "center",
      }}
    >
      <Glow top={-160} left={720} size={520} color="#0E7A5C" />
      <div style={{ transform: `scale(${logo}) rotate(${(1 - logo) * -8}deg)` }}>
        <LogoCross size={148} />
      </div>
      <div
        style={{
          marginTop: 42,
          fontSize: 104,
          fontWeight: 800,
          color: "#FFFFFF",
          letterSpacing: 4,
          opacity: title,
          transform: `translateY(${(1 - title) * 30}px)`,
        }}
      >
        FARMADON
      </div>
      <div
        style={{
          marginTop: 20,
          fontSize: 40,
          color: COLORS.accentLight,
          fontWeight: 600,
          opacity: sub,
          transform: `translateY(${(1 - sub) * 24}px)`,
        }}
      >
        Gestiona tu farmacia desde tu tablet
      </div>
      <div
        style={{
          marginTop: 48,
          background: COLORS.accent,
          color: "#FFFFFF",
          fontSize: 34,
          fontWeight: 800,
          padding: "24px 64px",
          borderRadius: 999,
          boxShadow: "0 20px 50px rgba(16,185,129,0.45)",
          opacity: button,
          transform: `scale(${button})`,
        }}
      >
        Empieza hoy
      </div>
    </AbsoluteFill>
  );
};

/* ---------------- Video completo ---------------- */
export const FarmadonPromo: React.FC = () => {
  return (
    <AbsoluteFill style={{ backgroundColor: COLORS.deep }}>
      <Sequence from={0} durationInFrames={95}>
        <SceneIntro />
      </Sequence>
      <Sequence from={95} durationInFrames={110}>
        <SceneBenefits />
      </Sequence>
      <Sequence from={205} durationInFrames={105}>
        <SceneTablet />
      </Sequence>
      <Sequence from={310} durationInFrames={80}>
        <SceneCTA />
      </Sequence>
    </AbsoluteFill>
  );
};
