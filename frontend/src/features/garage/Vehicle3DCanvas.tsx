import { Component, Suspense, useEffect, useMemo, useRef, type ReactNode } from 'react';
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { ContactShadows, OrbitControls, useGLTF } from '@react-three/drei';
import * as THREE from 'three';
import type { OrbitControls as OrbitControlsImpl } from 'three-stdlib';
import type { BodyStyle } from '../../api/types';

export type CameraPreset = 'iso' | 'front' | 'side' | 'rear';

interface Vehicle3DCanvasProps {
  mode: 'EXACT_GLB' | 'SILHOUETTE';
  assetLocation?: string | null;
  bodyStyle: BodyStyle;
  paintHex: string;
  cameraPreset: CameraPreset;
  autoRotate: boolean;
  onGlbError?: () => void;
}

class GlbErrorBoundary extends Component<
  { children: ReactNode; onError?: () => void },
  { hasError: boolean }
> {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch() {
    this.props.onError?.();
  }

  render() {
    if (this.state.hasError) {
      return null;
    }
    return this.props.children;
  }
}

function CameraController({
  preset,
  controlsRef,
}: {
  preset: CameraPreset;
  controlsRef: React.RefObject<OrbitControlsImpl | null>;
}) {
  const { camera } = useThree();

  useEffect(() => {
    const positions: Record<CameraPreset, [number, number, number]> = {
      iso: [4.2, 2.0, 4.4],
      front: [0, 1.35, 5.2],
      side: [5.4, 1.35, 0],
      rear: [0, 1.45, -5.2],
    };
    const [x, y, z] = positions[preset];
    camera.position.set(x, y, z);
    camera.lookAt(0, 0.55, 0);
    if (controlsRef.current) {
      controlsRef.current.target.set(0, 0.55, 0);
      controlsRef.current.update();
    }
  }, [preset, camera, controlsRef]);

  return null;
}

function ExactGlbModel({ url, paintHex }: { url: string; paintHex: string }) {
  const gltf = useGLTF(url, true);
  const cloned = useMemo(() => {
    const scene = gltf.scene.clone(true);
    const box = new THREE.Box3().setFromObject(scene);
    const size = box.getSize(new THREE.Vector3());
    const maxDim = Math.max(size.x, size.y, size.z, 0.001);
    const scale = 3.6 / maxDim;
    scene.scale.setScalar(scale);

    const center = box.getCenter(new THREE.Vector3());
    scene.position.set(-center.x * scale, -box.min.y * scale, -center.z * scale);

    scene.traverse((obj) => {
      if ((obj as THREE.Mesh).isMesh) {
        const mesh = obj as THREE.Mesh;
        const mat = mesh.material as THREE.MeshStandardMaterial | undefined;
        if (mat && typeof mat.name === 'string' && /paint|body|carpaint|exterior/i.test(mat.name)) {
          const clonedMat = mat.clone();
          clonedMat.color.set(paintHex);
          mesh.material = clonedMat;
        }
      }
    });
    return scene;
  }, [gltf.scene, paintHex]);

  return <primitive object={cloned} />;
}

interface Proportions {
  length: number;
  width: number;
  chassisHeight: number;
  cabinLength: number;
  cabinHeight: number;
  cabinOffsetZ: number;
  groundClearance: number;
  wheelRadius: number;
  pickupBed: boolean;
  twoWheeler: boolean;
}

function getBodyProportions(style: BodyStyle): Proportions {
  switch (style) {
    case 'SUV':
      return {
        length: 4.1,
        width: 1.85,
        chassisHeight: 0.72,
        cabinLength: 2.35,
        cabinHeight: 0.68,
        cabinOffsetZ: -0.25,
        groundClearance: 0.42,
        wheelRadius: 0.42,
        pickupBed: false,
        twoWheeler: false,
      };
    case 'SEDAN':
      return {
        length: 4.4,
        width: 1.78,
        chassisHeight: 0.56,
        cabinLength: 2.05,
        cabinHeight: 0.54,
        cabinOffsetZ: -0.1,
        groundClearance: 0.28,
        wheelRadius: 0.36,
        pickupBed: false,
        twoWheeler: false,
      };
    case 'HATCHBACK':
      return {
        length: 3.7,
        width: 1.72,
        chassisHeight: 0.6,
        cabinLength: 2.05,
        cabinHeight: 0.62,
        cabinOffsetZ: -0.35,
        groundClearance: 0.3,
        wheelRadius: 0.35,
        pickupBed: false,
        twoWheeler: false,
      };
    case 'MPV':
      return {
        length: 4.45,
        width: 1.82,
        chassisHeight: 0.68,
        cabinLength: 2.95,
        cabinHeight: 0.72,
        cabinOffsetZ: -0.25,
        groundClearance: 0.34,
        wheelRadius: 0.37,
        pickupBed: false,
        twoWheeler: false,
      };
    case 'PICKUP':
      return {
        length: 4.75,
        width: 1.88,
        chassisHeight: 0.72,
        cabinLength: 1.65,
        cabinHeight: 0.68,
        cabinOffsetZ: 0.55,
        groundClearance: 0.45,
        wheelRadius: 0.44,
        pickupBed: true,
        twoWheeler: false,
      };
    case 'COUPE':
    case 'CONVERTIBLE':
      return {
        length: 4.3,
        width: 1.84,
        chassisHeight: 0.52,
        cabinLength: 1.7,
        cabinHeight: style === 'CONVERTIBLE' ? 0.26 : 0.48,
        cabinOffsetZ: -0.15,
        groundClearance: 0.24,
        wheelRadius: 0.37,
        pickupBed: false,
        twoWheeler: false,
      };
    case 'MOTORCYCLE':
    case 'SCOOTER':
      return {
        length: 2.05,
        width: 0.55,
        chassisHeight: 0.45,
        cabinLength: 0.9,
        cabinHeight: 0.35,
        cabinOffsetZ: 0.25,
        groundClearance: 0.3,
        wheelRadius: style === 'SCOOTER' ? 0.26 : 0.35,
        pickupBed: false,
        twoWheeler: true,
      };
    default:
      return {
        length: 4.0,
        width: 1.76,
        chassisHeight: 0.62,
        cabinLength: 2.1,
        cabinHeight: 0.58,
        cabinOffsetZ: -0.2,
        groundClearance: 0.32,
        wheelRadius: 0.37,
        pickupBed: false,
        twoWheeler: false,
      };
  }
}

function GenericBodyStyleSilhouette({
  bodyStyle,
  paintHex,
}: {
  bodyStyle: BodyStyle;
  paintHex: string;
}) {
  const groupRef = useRef<THREE.Group>(null);
  const p = useMemo(() => getBodyProportions(bodyStyle), [bodyStyle]);

  useFrame((state) => {
    if (groupRef.current) {
      groupRef.current.position.y = Math.sin(state.clock.elapsedTime * 1.4) * 0.008;
    }
  });

  if (p.twoWheeler) {
    const axleZ = p.length * 0.36;
    return (
      <group ref={groupRef}>
        <mesh position={[0, p.wheelRadius + 0.26, 0]} castShadow>
          <boxGeometry args={[0.32, 0.32, p.length * 0.68]} />
          <meshStandardMaterial color={paintHex} metalness={0.55} roughness={0.35} />
        </mesh>
        <mesh position={[0, p.wheelRadius + 0.5, 0.35]} rotation={[-0.35, 0, 0]} castShadow>
          <boxGeometry args={[0.14, 0.5, 0.22]} />
          <meshStandardMaterial color="#334155" metalness={0.5} roughness={0.4} />
        </mesh>
        <mesh position={[0, p.wheelRadius + 0.72, 0.28]} castShadow>
          <boxGeometry args={[0.72, 0.06, 0.08]} />
          <meshStandardMaterial color="#94a3b8" metalness={0.7} roughness={0.3} />
        </mesh>
        <mesh position={[0, p.wheelRadius + 0.44, -0.22]} castShadow>
          <boxGeometry args={[0.26, 0.12, 0.75]} />
          <meshStandardMaterial color="#1e293b" roughness={0.8} />
        </mesh>
        {[axleZ, -axleZ].map((z, idx) => (
          <mesh key={idx} position={[0, p.wheelRadius, z]} rotation={[0, 0, Math.PI / 2]} castShadow>
            <cylinderGeometry args={[p.wheelRadius, p.wheelRadius, 0.14, 28]} />
            <meshStandardMaterial color="#0f172a" roughness={0.85} />
          </mesh>
        ))}
      </group>
    );
  }

  const axleZ = p.length * 0.32;
  const wheelX = p.width * 0.47;
  const lowerCenterY = p.groundClearance + p.chassisHeight / 2;
  const upperCenterY = p.groundClearance + p.chassisHeight + p.cabinHeight / 2;

  return (
    <group ref={groupRef}>
      {/* Main Lower Body */}
      <mesh position={[0, lowerCenterY, 0]} castShadow receiveShadow>
        <boxGeometry args={[p.width, p.chassisHeight, p.length]} />
        <meshStandardMaterial color={paintHex} metalness={0.58} roughness={0.32} />
      </mesh>

      {/* Cabin / Greenhouse */}
      <mesh position={[0, upperCenterY, p.cabinOffsetZ]} castShadow receiveShadow>
        <boxGeometry args={[p.width * 0.86, p.cabinHeight, p.cabinLength]} />
        <meshStandardMaterial color="#1e293b" metalness={0.25} roughness={0.18} opacity={0.92} transparent />
      </mesh>

      {/* Cabin Roof Cap */}
      {bodyStyle !== 'CONVERTIBLE' && (
        <mesh
          position={[0, p.groundClearance + p.chassisHeight + p.cabinHeight + 0.02, p.cabinOffsetZ]}
          castShadow
        >
          <boxGeometry args={[p.width * 0.84, 0.05, p.cabinLength * 0.96]} />
          <meshStandardMaterial color={paintHex} metalness={0.6} roughness={0.3} />
        </mesh>
      )}

      {/* Pickup Cargo Bed Walls */}
      {p.pickupBed && (
        <mesh position={[0, p.groundClearance + p.chassisHeight + 0.12, -1.2]} castShadow>
          <boxGeometry args={[p.width * 0.94, 0.24, 1.55]} />
          <meshStandardMaterial color={paintHex} metalness={0.45} roughness={0.45} />
        </mesh>
      )}

      {/* Headlight & Taillight Bars */}
      <mesh position={[0, lowerCenterY + 0.08, p.length / 2 + 0.01]}>
        <boxGeometry args={[p.width * 0.82, 0.1, 0.04]} />
        <meshStandardMaterial color="#e2e8f0" emissive="#bae6fd" emissiveIntensity={0.65} />
      </mesh>
      <mesh position={[0, lowerCenterY + 0.08, -p.length / 2 - 0.01]}>
        <boxGeometry args={[p.width * 0.82, 0.1, 0.04]} />
        <meshStandardMaterial color="#ef4444" emissive="#dc2626" emissiveIntensity={0.7} />
      </mesh>

      {/* 4 Wheels with Alloy Hubs */}
      {[
        [-wheelX, axleZ],
        [wheelX, axleZ],
        [-wheelX, -axleZ],
        [wheelX, -axleZ],
      ].map(([x, z], idx) => (
        <group key={idx} position={[x, p.wheelRadius, z]} rotation={[0, 0, Math.PI / 2]}>
          <mesh castShadow>
            <cylinderGeometry args={[p.wheelRadius, p.wheelRadius, 0.24, 28]} />
            <meshStandardMaterial color="#0f172a" roughness={0.85} />
          </mesh>
          <mesh>
            <cylinderGeometry args={[p.wheelRadius * 0.62, p.wheelRadius * 0.62, 0.25, 20]} />
            <meshStandardMaterial color="#cbd5e1" metalness={0.8} roughness={0.25} />
          </mesh>
        </group>
      ))}
    </group>
  );
}

export default function Vehicle3DCanvas({
  mode,
  assetLocation,
  bodyStyle,
  paintHex,
  cameraPreset,
  autoRotate,
  onGlbError,
}: Vehicle3DCanvasProps) {
  const controlsRef = useRef<OrbitControlsImpl | null>(null);

  return (
    <Canvas
      shadows
      dpr={[1, 2]}
      camera={{ position: [4.2, 2.0, 4.4], fov: 40 }}
      className="h-full w-full"
    >
      <color attach="background" args={['#09070F']} />
      <ambientLight intensity={0.75} />
      <hemisphereLight args={['#f8f7fc', '#171027', 0.65]} />
      <directionalLight
        position={[5, 8, 5]}
        intensity={1.55}
        castShadow
        shadow-mapSize-width={1024}
        shadow-mapSize-height={1024}
      />
      <directionalLight position={[-5, 3, -5]} intensity={0.65} color="#FF278B" />
      <directionalLight position={[4, 2, -4]} intensity={0.45} color="#35D9E8" />

      <CameraController preset={cameraPreset} controlsRef={controlsRef} />

      {mode === 'EXACT_GLB' && assetLocation ? (
        <GlbErrorBoundary onError={onGlbError}>
          <Suspense fallback={<GenericBodyStyleSilhouette bodyStyle={bodyStyle} paintHex={paintHex} />}>
            <ExactGlbModel url={assetLocation} paintHex={paintHex} />
          </Suspense>
        </GlbErrorBoundary>
      ) : (
        <GenericBodyStyleSilhouette bodyStyle={bodyStyle} paintHex={paintHex} />
      )}

      {/* Vice City Neon Turntable Ring */}
      <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0.002, 0]} receiveShadow>
        <ringGeometry args={[2.1, 2.55, 64]} />
        <meshBasicMaterial color="#FF278B" transparent opacity={0.28} />
      </mesh>
      <ContactShadows position={[0, 0, 0]} opacity={0.55} scale={10} blur={2.4} far={4} />

      <OrbitControls
        ref={controlsRef}
        enablePan={false}
        minDistance={2.8}
        maxDistance={9}
        maxPolarAngle={Math.PI / 2 - 0.04}
        autoRotate={autoRotate}
        autoRotateSpeed={1.2}
      />
    </Canvas>
  );
}
