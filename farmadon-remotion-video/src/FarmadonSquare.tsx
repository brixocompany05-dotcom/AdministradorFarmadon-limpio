import React from "react";
import {
  AbsoluteFill,
  Easing,
  Sequence,
  interpolate,
  spring,
  useCurrentFrame,
  useVideoConfig,
} from "remotion";

const FONT =
  'Inter, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif';

const BG = "#F6F6F3";
const INK = "#111418";
const MUTED = "#6B7280";
const GREEN = "#0E9F6E";
const GREEN_SOFT = "#E4F5EE";
const BEZEL = "#10151D";
const TILE_BG = "#FFFFFF";
const SCREEN_BG = "#FFFFFF";

const clamp = {
  extrapolateLeft: "clamp" as const,
  extrapolateRight: "clamp" as const,
};

/* ---------- Marca Farmadon ---------- */
const Mark: React.FC<{ size: number }> = ({ size }) => {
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
        border: "1px solid #E3E6E1",
        boxShadow: "0 18px 44px rgba(16,24,16,0.16)",
        position: "relative",
        flexShrink: 0,
      }}
    >
      <div
        style={{
          position: "absolute",
          left: "50%",
          top: "50%",
          transform: "translate(-50%, -50%)",
          width: arm,
          height: bar,
          borderRadius: radius,
          background: GREEN,
        }}
      />
      <div
        style={{
          position: "absolute",
          left: "50%",
          top: "50%",
          transform: "translate(-50%, -50%)",
          width: bar,
          height: arm,
          borderRadius: radius,
          background: GREEN,
        }}
      />
    </div>
  );
};

/* ---------- Pantallas del dispositivo ---------- */
type ScreenMode = "catalog" | "pay" | "success";

const CATALOG: { name: string; bg: string; dot: string }[] = [
  { name: "Paracetamol", bg: "#EAF3FF", dot: "#3B82F6" },
  { name: "Ibuprofeno", bg: "#FFF1E5", dot: "#F59E0B" },
  { name: "Vitamina C", bg: "#FFF6DB", dot: "#EAB308" },
  { name: "Alcohol 96°", bg: "#EAFBF3", dot: "#10B981" },
  { name: "Amoxicilina", bg: "#F3EFFF", dot: "#8B5CF6" },
  { name: "Omeprazol", bg: "#FFEAF3", dot: "#EC4899" },
  { name: "Jarabe", bg: "#E5F7FF", dot: "#06B6D4" },
  { name: "Termómetro", bg: "#EEF2F7", dot: "#64748B" },
  { name: "Guantes", bg: "#EAFBF3", dot: "#10B981" },
  { name: "Mascarilla", bg: "#EAF3FF", dot: "#3B82F6" },
  { name: "Bloqueador", bg: "#FFF6DB", dot: "#EAB308" },
  { name: "Colirio", bg: "#F3EFFF", dot: "#8B5CF6" },
];

const CatalogScreen: React.FC<{ s: number }> = ({ s }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  return (
    <div
      style={{
        display: "flex",
        width: "100%",
        height: "100%",
        background: SCREEN_BG,
      }}
    >
      <div
        style={{
          flex: 1,
          display: "flex",
          flexDirection: "column",
          padding: `${26 * s}px ${28 * s}px`,
        }}
      >
        <div
          style={{
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
          }}
        >
          <div style={{ fontSize: 26 * s, fontWeight: 800, color: INK }}>
            Catálogo
          </div>
          <div
            style={{
              width: 190 * s,
              height: 36 * s,
              borderRadius: 18 * s,
              background: "#EFF1F4",
            }}
          />
        </div>
        <div
          style={{
            marginTop: 20 * s,
            display: "grid",
            gridTemplateColumns: "repeat(4, 1fr)",
            gap: 12 * s,
          }}
        >
          {CATALOG.map((item, i) => {
            const pop = spring({
              frame: frame - 8 - i * 3,
              fps,
              config: { damping: 20, stiffness: 120 },
            });
            return (
              <div
                key={item.name}
                style={{
                  height: 104 * s,
                  borderRadius: 16 * s,
                  background: item.bg,
                  display: "flex",
                  flexDirection: "column",
                  alignItems: "center",
                  justifyContent: "center",
                  gap: 10 * s,
                  opacity: pop,
                  transform: `scale(${0.7 + pop * 0.3})`,
                }}
              >
                <div
                  style={{
                    width: 44 * s,
                    height: 34 * s,
                    borderRadius: 10 * s,
                    background: "#FFFFFF",
                    boxShadow: `inset 0 0 0 ${3 * s}px ${item.dot}`,
                  }}
                />
                <div
                  style={{
                    fontSize: 19 * s,
                    fontWeight: 600,
                    color: "#374151",
                    whiteSpace: "nowrap",
                  }}
                >
                  {item.name}
                </div>
              </div>
            );
          })}
        </div>
        <div
          style={{
            marginTop: "auto",
            display: "flex",
            alignItems: "center",
            gap: 12 * s,
          }}
        >
          {[0, 1, 2].map((i) => (
            <div
              key={i}
              style={{
                width: 64 * s,
                height: 44 * s,
                borderRadius: 12 * s,
                background: "#EFF6FF",
                border: `${2 * s}px solid #DBEAFE`,
              }}
            />
          ))}
          <div
            style={{
              marginLeft: "auto",
              background: GREEN,
              color: "#FFFFFF",
              fontSize: 24 * s,
              fontWeight: 800,
              padding: `${14 * s}px ${30 * s}px`,
              borderRadius: 14 * s,
            }}
          >
            Cobrar $59.13
          </div>
        </div>
      </div>
      <div
        style={{
          width: "23%",
          background: BEZEL,
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          paddingTop: 34 * s,
          gap: 22 * s,
        }}
      >
        <div
          style={{
            width: 62 * s,
            height: 62 * s,
            borderRadius: 18 * s,
            border: `${4 * s}px solid rgba(255,255,255,0.85)`,
          }}
        />
        <div
          style={{
            width: 56 * s,
            height: 40 * s,
            borderRadius: 8 * s,
            border: `${3 * s}px solid rgba(255,255,255,0.4)`,
          }}
        />
        <div
          style={{
            fontSize: 20 * s,
            color: "rgba(255,255,255,0.55)",
            fontWeight: 600,
          }}
        >
          Acerca
        </div>
      </div>
    </div>
  );
};

const PAY_ITEMS = [
  { name: "Paracetamol", price: "$12.50" },
  { name: "Vitamina C", price: "$24.00" },
  { name: "Alcohol 96°", price: "$8.00" },
  { name: "Mascarilla", price: "$14.63" },
];

const PayScreen: React.FC<{ s: number }> = ({ s }) => (
  <div
    style={{
      width: "100%",
      height: "100%",
      background: "#0B0F14",
      display: "flex",
      padding: `${34 * s}px ${40 * s}px`,
      gap: 30 * s,
    }}
  >
    <div style={{ flex: 1, display: "flex", flexDirection: "column" }}>
      <div
        style={{
          fontSize: 46 * s,
          fontWeight: 800,
          fontStyle: "italic",
          color: "#FFFFFF",
        }}
      >
        Pagar $59.13
      </div>
      <div
        style={{
          marginTop: 30 * s,
          display: "flex",
          flexDirection: "column",
          gap: 16 * s,
        }}
      >
        {PAY_ITEMS.map((item) => (
          <div
            key={item.name}
            style={{
              display: "flex",
              justifyContent: "space-between",
              fontSize: 23 * s,
              color: "#CBD5E1",
              fontWeight: 500,
            }}
          >
            <span>{item.name}</span>
            <span style={{ color: "#FFFFFF", fontWeight: 700 }}>{item.price}</span>
          </div>
        ))}
      </div>
      <div
        style={{
          marginTop: "auto",
          borderTop: `${2 * s}px solid rgba(255,255,255,0.18)`,
          paddingTop: 18 * s,
          display: "flex",
          justifyContent: "space-between",
          fontSize: 26 * s,
          fontWeight: 800,
          color: "#FFFFFF",
        }}
      >
        <span>Total</span>
        <span>$59.13</span>
      </div>
    </div>
    <div
      style={{
        width: "26%",
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        paddingTop: 20 * s,
        gap: 20 * s,
      }}
    >
      <div
        style={{
          width: 104 * s,
          height: 104 * s,
          borderRadius: 28 * s,
          border: `${5 * s}px solid #FFFFFF`,
          boxShadow: `0 0 ${26 * s}px rgba(52,211,153,0.8)`,
        }}
      />
      <div
        style={{
          fontSize: 20 * s,
          color: "#94A3B8",
          fontWeight: 600,
          textAlign: "center",
          lineHeight: 1.35,
        }}
      >
        Acerca la tarjeta
        <br />o el celular
      </div>
    </div>
  </div>
);

const SuccessScreen: React.FC<{ s: number; delay?: number }> = ({
  s,
  delay = 0,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const pop = spring({
    frame: frame - delay,
    fps,
    config: { damping: 14, stiffness: 110 },
  });
  return (
    <div
      style={{
        width: "100%",
        height: "100%",
        background: "#FFFFFF",
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        justifyContent: "center",
        gap: 22 * s,
      }}
    >
      <div style={{ fontSize: 24 * s, color: MUTED, fontWeight: 600 }}>
        $59.13
      </div>
      <div
        style={{
          width: 150 * s,
          height: 150 * s,
          borderRadius: "50%",
          border: `${5 * s}px solid ${INK}`,
          display: "flex",
          alignItems: "center",
          justifyContent: "center",
          fontSize: 82 * s,
          fontWeight: 800,
          color: INK,
          transform: `scale(${pop})`,
        }}
      >
        ✓
      </div>
      <div style={{ fontSize: 27 * s, color: MUTED, fontWeight: 600 }}>
        Aprobada
      </div>
    </div>
  );
};

const Screen: React.FC<{ mode: ScreenMode; s: number; successDelay?: number }> = ({
  mode,
  s,
  successDelay,
}) => {
  if (mode === "pay") return <PayScreen s={s} />;
  if (mode === "success") return <SuccessScreen s={s} delay={successDelay ?? 0} />;
  return <CatalogScreen s={s} />;
};

/* ---------- Dispositivo (tablet + base) ---------- */
const Device: React.FC<{
  width: number;
  front: ScreenMode;
  back?: ScreenMode;
  rotationY?: number;
  successDelay?: number;
}> = ({ width, front, back, rotationY = 0, successDelay }) => {
  const s = width / 920;
  const tabletH = width * 0.7;
  const pad = 20 * s;
  return (
    <div
      style={{
        width,
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        perspective: 1500,
      }}
    >
      <div
        style={{
          width,
          height: tabletH,
          background: BEZEL,
          borderRadius: 44 * s,
          boxShadow: `0 ${34 * s}px ${70 * s}px rgba(15,23,32,0.30)`,
          position: "relative",
          transform: `rotateY(${rotationY}deg) rotateX(2deg)`,
          transformStyle: "preserve-3d",
          zIndex: 2,
        }}
      >
        <div
          style={{
            position: "absolute",
            inset: pad,
            borderRadius: 28 * s,
            overflow: "hidden",
            backfaceVisibility: "hidden",
          }}
        >
          <Screen mode={front} s={s} successDelay={successDelay} />
        </div>
        {back ? (
          <div
            style={{
              position: "absolute",
              inset: pad,
              borderRadius: 28 * s,
              overflow: "hidden",
              backfaceVisibility: "hidden",
              transform: "rotateY(180deg)",
            }}
          >
            <Screen mode={back} s={s} successDelay={successDelay} />
          </div>
        ) : null}
      </div>
      <div
        style={{
          width: width * 0.34,
          height: 92 * s,
          background: "linear-gradient(180deg, #FFFFFF 0%, #DCE2E7 100%)",
          border: "1px solid #CBD3DA",
          boxShadow: "0 8px 20px rgba(15,23,32,0.10)",
          marginTop: -6 * s,
          zIndex: 1,
        }}
      />
      <div
        style={{
          width: width * 0.58,
          height: 44 * s,
          borderRadius: 20 * s,
          background: "linear-gradient(180deg, #FFFFFF 0%, #DDE3E8 100%)",
          border: "1px solid #CBD3DA",
          boxShadow: "0 14px 28px rgba(15,23,32,0.16)",
          marginTop: -4 * s,
        }}
      />
      <div
        style={{
          width: width * 0.62,
          height: 28 * s,
          borderRadius: "50%",
          background: "rgba(15,23,32,0.20)",
          filter: `blur(${14 * s}px)`,
          marginTop: 16 * s,
        }}
      />
    </div>
  );
};

const Caption: React.FC<{ text: string; delay?: number }> = ({
  text,
  delay = 0,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const s = spring({ frame: frame - delay, fps, config: { damping: 200 } });
  return (
    <div
      style={{
        position: "absolute",
        bottom: 78,
        left: 0,
        right: 0,
        textAlign: "center",
        fontSize: 47,
        fontWeight: 700,
        color: INK,
        letterSpacing: -0.5,
        opacity: s,
        transform: `translateY(${(1 - s) * 26}px)`,
      }}
    >
      {text}
    </div>
  );
};

const stageBg =
  "radial-gradient(circle at 50% 36%, #FFFFFF 0%, #F2F3F0 58%, #E8EAE6 100%)";

/* ---------- Escena 1: héroe con pullback ---------- */
const SceneHero: React.FC = () => {
  const frame = useCurrentFrame();
  const camera = interpolate(frame, [0, 80], [1.65, 1], {
    ...clamp,
    easing: Easing.out(Easing.cubic),
  });
  const rotationY = Math.sin(frame * 0.022) * 16 - 4;
  return (
    <AbsoluteFill style={{ background: stageBg, fontFamily: FONT }}>
      <AbsoluteFill
        style={{
          alignItems: "center",
          justifyContent: "center",
          paddingBottom: 130,
          transform: `scale(${camera})`,
        }}
      >
        <Device width={880} front="catalog" rotationY={rotationY} />
      </AbsoluteFill>
      <Caption text="Tu farmacia, en una sola tablet" delay={70} />
    </AbsoluteFill>
  );
};

/* ---------- Escena 2: giro 180° hacia el cliente ---------- */
const SceneSwivel: React.FC = () => {
  const frame = useCurrentFrame();
  const rotationY = interpolate(frame, [28, 88], [0, 180], {
    ...clamp,
    easing: Easing.inOut(Easing.cubic),
  });
  const back: ScreenMode = frame >= 118 ? "success" : "pay";
  return (
    <AbsoluteFill style={{ background: stageBg, fontFamily: FONT }}>
      <AbsoluteFill
        style={{
          alignItems: "center",
          justifyContent: "center",
          paddingBottom: 130,
        }}
      >
        <Device
          width={880}
          front="catalog"
          back={back}
          rotationY={rotationY}
          successDelay={118}
        />
      </AbsoluteFill>
      <Caption text="Gíralo hacia el cliente y cobra en segundos" delay={16} />
    </AbsoluteFill>
  );
};

/* ---------- Escena 3: tríptico de pago ---------- */
const TapPhone: React.FC<{ width: number }> = ({ width }) => {
  const s = width / 300;
  return (
    <div
      style={{
        width,
        height: width * 2.02,
        background: BEZEL,
        borderRadius: 38 * s,
        padding: 12 * s,
        boxShadow: "0 24px 50px rgba(15,23,32,0.28)",
      }}
    >
      <div
        style={{
          width: "100%",
          height: "100%",
          background: "#FFFFFF",
          borderRadius: 28 * s,
          overflow: "hidden",
          display: "flex",
          flexDirection: "column",
        }}
      >
        <div
          style={{
            height: "34%",
            background: "linear-gradient(135deg, #2563EB 0%, #1D4ED8 100%)",
            padding: `${18 * s}px ${20 * s}px`,
            display: "flex",
            justifyContent: "flex-end",
            alignItems: "flex-start",
          }}
        >
          <div
            style={{
              color: "#FFFFFF",
              fontStyle: "italic",
              fontWeight: 800,
              fontSize: 26 * s,
              letterSpacing: 2 * s,
            }}
          >
            •••• 4242
          </div>
        </div>
        <div
          style={{
            flex: 1,
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            justifyContent: "center",
            gap: 14 * s,
          }}
        >
          <div
            style={{
              width: 84 * s,
              height: 84 * s,
              borderRadius: "50%",
              border: `${5 * s}px solid ${GREEN}`,
              color: GREEN,
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              fontSize: 44 * s,
              fontWeight: 800,
            }}
          >
            ✓
          </div>
          <div style={{ fontSize: 20 * s, color: MUTED, fontWeight: 600 }}>
            Listo
          </div>
        </div>
        <div style={{ display: "flex", height: 16 * s }}>
          <div style={{ flex: 1, background: "#F59E0B" }} />
          <div style={{ flex: 1, background: "#111418" }} />
          <div style={{ flex: 1, background: "#2563EB" }} />
        </div>
      </div>
    </div>
  );
};

const TriptychPanel: React.FC<{ delay: number; children: React.ReactNode }> = ({
  delay,
  children,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const s = spring({
    frame: frame - delay,
    fps,
    config: { damping: 20, stiffness: 85 },
  });
  return (
    <div
      style={{
        width: 560,
        height: 780,
        borderRadius: 40,
        background: "linear-gradient(160deg, #FFFFFF 0%, #ECEEEA 100%)",
        border: "1px solid #E3E6E1",
        boxShadow: "0 24px 60px rgba(15,23,32,0.10)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        overflow: "hidden",
        opacity: s,
        transform: `translateY(${(1 - s) * 60}px) scale(${0.9 + s * 0.1})`,
      }}
    >
      {children}
    </div>
  );
};

const SceneTriptych: React.FC = () => (
  <AbsoluteFill style={{ background: BG, fontFamily: FONT }}>
    <AbsoluteFill
      style={{
        flexDirection: "row",
        alignItems: "center",
        justifyContent: "center",
        gap: 30,
        paddingBottom: 150,
      }}
    >
      <TriptychPanel delay={4}>
        <Device width={470} front="catalog" rotationY={-12} />
      </TriptychPanel>
      <TriptychPanel delay={20}>
        <Device width={470} front="pay" rotationY={9} />
      </TriptychPanel>
      <TriptychPanel delay={36}>
        <div style={{ transform: "rotate(5deg)" }}>
          <TapPhone width={238} />
        </div>
      </TriptychPanel>
    </AbsoluteFill>
    <Caption text="Paga con tarjeta o celular, como prefieran" delay={58} />
  </AbsoluteFill>
);

/* ---------- Escena 4: mosaico de tomas ---------- */
const MosaicTile: React.FC<{
  delay: number;
  style: React.CSSProperties;
  bg: string;
  children: React.ReactNode;
}> = ({ delay, style, bg, children }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const s = spring({
    frame: frame - delay,
    fps,
    config: { damping: 19, stiffness: 85 },
  });
  return (
    <div
      style={{
        position: "absolute",
        borderRadius: 38,
        background: bg,
        border: "1px solid #E3E6E1",
        boxShadow: "0 20px 50px rgba(15,23,32,0.09)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        overflow: "hidden",
        opacity: s,
        transform: `scale(${0.85 + s * 0.15}) translateY(${(1 - s) * 36}px)`,
        ...style,
      }}
    >
      {children}
    </div>
  );
};

const IconBoxes: React.FC = () => (
  <div style={{ display: "flex", flexDirection: "column", gap: 10, alignItems: "center" }}>
    <div style={{ display: "flex", gap: 10 }}>
      <div style={{ width: 74, height: 52, borderRadius: 12, background: GREEN }} />
      <div style={{ width: 74, height: 52, borderRadius: 12, background: "#34D399" }} />
    </div>
    <div style={{ display: "flex", gap: 10 }}>
      <div style={{ width: 74, height: 52, borderRadius: 12, background: "#A7F3D0" }} />
      <div style={{ width: 74, height: 52, borderRadius: 12, background: GREEN }} />
    </div>
    <div style={{ fontSize: 30, fontWeight: 800, color: INK, marginTop: 14 }}>
      Inventario
    </div>
    <div style={{ fontSize: 23, color: MUTED, fontWeight: 600 }}>
      Stock por sede y lote
    </div>
  </div>
);

const IconChart: React.FC = () => (
  <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 18 }}>
    <div style={{ display: "flex", alignItems: "flex-end", gap: 14, height: 120 }}>
      {[44, 78, 60, 104, 88].map((h, i) => (
        <div
          key={i}
          style={{
            width: 34,
            height: h,
            borderRadius: 9,
            background: i === 3 ? "#34D399" : GREEN,
          }}
        />
      ))}
    </div>
    <div style={{ fontSize: 30, fontWeight: 800, color: INK }}>Caja al día</div>
    <div style={{ fontSize: 23, color: MUTED, fontWeight: 600 }}>
      Cada movimiento registrado
    </div>
  </div>
);

const SceneMosaic: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const check = spring({
    frame: frame - 34,
    fps,
    config: { damping: 14, stiffness: 110 },
  });
  return (
    <AbsoluteFill style={{ background: BG, fontFamily: FONT }}>
      <MosaicTile delay={0} bg="#EFF1EE" style={{ left: 170, top: 150, width: 430, height: 330 }}>
        <IconBoxes />
      </MosaicTile>
      <MosaicTile delay={10} bg="#FFFFFF" style={{ left: 650, top: 130, width: 620, height: 600 }}>
        <Device width={500} front="catalog" rotationY={-10} />
      </MosaicTile>
      <MosaicTile delay={20} bg="#EFF1EE" style={{ left: 1320, top: 150, width: 430, height: 340 }}>
        <Device width={360} front="pay" rotationY={8} />
      </MosaicTile>
      <MosaicTile delay={28} bg={GREEN_SOFT} style={{ left: 170, top: 520, width: 430, height: 360 }}>
        <div
          style={{
            width: 150,
            height: 150,
            borderRadius: "50%",
            border: `6px solid ${INK}`,
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            fontSize: 82,
            fontWeight: 800,
            color: INK,
            transform: `scale(${check})`,
          }}
        >
          ✓
        </div>
      </MosaicTile>
      <MosaicTile delay={38} bg="#FFFFFF" style={{ left: 1320, top: 530, width: 430, height: 350 }}>
        <IconChart />
      </MosaicTile>
      <Caption text="Inventario, ventas y caja. Todo en orden." delay={52} />
    </AbsoluteFill>
  );
};

/* ---------- Escena 5: zoom al logo + cierre ---------- */
const SceneFinale: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const zoom = interpolate(frame, [0, 58], [1, 2.9], {
    ...clamp,
    easing: Easing.inOut(Easing.cubic),
  });
  const white = interpolate(frame, [50, 74], [0, 1], clamp);
  const cardIn = spring({
    frame: frame - 62,
    fps,
    config: { damping: 200 },
  });
  const markIn = spring({
    frame: frame - 58,
    fps,
    config: { damping: 16, stiffness: 100 },
  });
  return (
    <AbsoluteFill style={{ background: stageBg, fontFamily: FONT }}>
      <AbsoluteFill
        style={{
          alignItems: "center",
          justifyContent: "center",
          transform: `scale(${zoom})`,
          transformOrigin: "50% 66%",
        }}
      >
        <Device width={880} front="catalog" rotationY={-12} />
      </AbsoluteFill>
      <AbsoluteFill
        style={{
          background: BG,
          opacity: white,
          alignItems: "center",
          justifyContent: "center",
        }}
      >
        <div
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            opacity: cardIn,
            transform: `translateY(${(1 - cardIn) * 24}px)`,
          }}
        >
          <div style={{ transform: `scale(${markIn})` }}>
            <Mark size={150} />
          </div>
          <div
            style={{
              marginTop: 44,
              fontSize: 88,
              fontWeight: 800,
              letterSpacing: 10,
              color: INK,
            }}
          >
            FARMADON
          </div>
          <div
            style={{
              marginTop: 18,
              fontSize: 32,
              fontWeight: 600,
              color: MUTED,
            }}
          >
            El sistema de tu farmacia
          </div>
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

/* ---------- Video completo estilo anuncio de producto ---------- */
export const FarmadonSquare: React.FC = () => {
  return (
    <AbsoluteFill style={{ backgroundColor: BG }}>
      <Sequence from={0} durationInFrames={150}>
        <SceneHero />
      </Sequence>
      <Sequence from={150} durationInFrames={150}>
        <SceneSwivel />
      </Sequence>
      <Sequence from={300} durationInFrames={120}>
        <SceneTriptych />
      </Sequence>
      <Sequence from={420} durationInFrames={120}>
        <SceneMosaic />
      </Sequence>
      <Sequence from={540} durationInFrames={120}>
        <SceneFinale />
      </Sequence>
    </AbsoluteFill>
  );
};
