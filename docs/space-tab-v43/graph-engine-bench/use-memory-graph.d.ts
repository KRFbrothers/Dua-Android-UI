/**
 * Type definitions for `use-memory-graph.js` (v7).
 *
 * These types are hand-written against the runtime file, not generated, so
 * every field here is one the hook actually sets. The companion
 * `usage-example.ts` is compiled with `tsc --noEmit --strict` against this
 * file, which is what keeps the two from drifting: if the hook gains a status
 * field and this file does not, the example stops compiling.
 *
 * The hook is a plain UMD script (no bundler, no ESM), so it is declared as a
 * global. If you import it through a bundler, add a one-line shim:
 *
 *   import 'use-memory-graph.js';
 *   declare const useMemoryGraph: UseMemoryGraph;
 */

/* ============================================================
   Graph data
   ============================================================ */

/** A node. `id` must be unique within a graph; `label` is drawn on the canvas. */
export interface GraphNode {
  /** Stable unique id. Used as the cache key and the merge identity. */
  id: string;
  /** Text drawn beside the node. Rendered with fillText, never as HTML. */
  label?: string;
  /** Drawn radius in CSS pixels. Defaults to a size derived from degree. */
  radius?: number;
  /** Physics mass. Heavier nodes move less. Defaults to 1. */
  mass?: number;
  /** Free-form payload — the graph never reads it, it is yours to keep. */
  [extra: string]: unknown;
}

/** An edge. `source`/`target` are node ids. */
export interface GraphEdge {
  source: string;
  target: string;
  /** Spring strength multiplier. Defaults to 1. */
  strength?: number;
  [extra: string]: unknown;
}

/** The shape the hook accepts as `data`. `links` is accepted as an alias of `edges`. */
export interface GraphData {
  nodes: GraphNode[];
  edges?: GraphEdge[];
  links?: GraphEdge[];
}

/* ============================================================
   Enums (string unions — the runtime uses plain strings)
   ============================================================ */

/** Which force model runs. */
export type Engine = 'force' | 'fa2';

/** Where the graph is drawn. `init` before the first frame, `dead` after a fatal error. */
export type Mode = 'init' | 'offscreen' | 'worker' | 'main' | 'dead' | 'error';

/**
 * Cache state.
 *  - `off`      caching disabled by option
 *  - `opening`  IndexedDB open in flight
 *  - `ready`    IndexedDB usable
 *  - `memory`   IndexedDB unavailable (private mode, quota, blocked) — in-memory only
 *  - `miss`     cache read, nothing stored for this key
 *  - `hit`      cache read, layout restored
 *  - `stale`    cache read, but the stored graph version is older than requested
 */
export type CacheState = 'off' | 'opening' | 'ready' | 'memory' | 'miss' | 'hit' | 'stale';

/** FA2 sub-mode, as exposed by the demo's segmented control. */
export type Fa2Mode = 'plain' | 'linlog' | 'mt';

/**
 * Transport used by the multi-threaded FA2 repulsion pass.
 * `'sab'` needs a cross-origin isolated page (COOP + COEP); `'xfer'` works
 * everywhere; `'auto'` picks `'sab'` when available and falls back to `'xfer'`.
 */
export type Fa2Transport = 'auto' | 'sab' | 'xfer';

/* ============================================================
   Options
   ============================================================ */

export interface UseMemoryGraphOptions {
  /** Graph to render. Changing the object identity triggers load (first) or merge (after). */
  data?: GraphData;

  /** Force model. Default `'force'`. */
  engine?: Engine;

  /**
   * Rendering mode. Default `'auto'`, which picks `offscreen` when
   * OffscreenCanvas + Worker are both available, else `worker`, else `main`.
   */
  mode?: 'auto' | 'offscreen' | 'worker' | 'main';

  /** Enable the IndexedDB layout cache. Default `true`. */
  cache?: boolean;

  /** Cache namespace. Two graphs sharing a key will overwrite each other. Default `'hook'`. */
  cacheKey?: string;

  /** Bump to invalidate every cached layout under `cacheKey`. Default `1`. */
  graphVersion?: number;

  /** URL of the physics worker, resolved relative to the page. Default `'force-worker.js'`. */
  workerUrl?: string;

  /** Pause the simulation when the tab is hidden. Default `true`. */
  autoPause?: boolean;

  /** Minimum ms between `status` updates. Default `250`. */
  throttleMs?: number;

  /**
   * FA2 only: use log(1+d) attraction (Noack's LinLog) instead of d².
   * Tight clusters, long bridges. Default `false`.
   */
  linLog?: boolean;

  /**
   * FA2 only: split the repulsion pass across this many sub-workers.
   * `1` = single-threaded. Clamped to 1..8. Default `1`.
   * Inert when `engine` is `'force'`.
   */
  threads?: number;

  /**
   * FA2 only: Gephi's "Strong Gravity". Gravity is scaled by `(1 + degree)`
   * and has no distance term, so hubs are held as hard at the edge as at the
   * centre and the graph stays compact. Default `true` (the engine default).
   * Set `false` for plain `kg * d` gravity, which lets communities drift apart.
   */
  strongGravity?: boolean;

  /**
   * FA2 only: Gephi's "Dissuade Hubs". Attraction is divided by `(1 + degree)`
   * of the endpoint, so hubs pull weakly and drift to the periphery instead of
   * sitting in the middle. Independent of `strongGravity` and composes with
   * `linLog`. Default `false`.
   */
  dissuadeHubs?: boolean;

  /**
   * FA2 only: transport for the multi-threaded repulsion pass.
   * Default `'auto'`. Inert when `threads` is `1`.
   */
  transport?: Fa2Transport;
}

/* ============================================================
   Status
   ============================================================ */

export interface MemoryGraphStatus {
  /** Where the graph is being drawn. */
  mode: Mode;
  /** Simulation temperature, 1 → 0. `0` means settled. */
  alpha: number;
  /** Ticks per second, measured over a rolling window. */
  tps: number;
  /** Nodes currently in the graph. */
  nodeCount: number;
  /** Edges currently in the graph. */
  edgeCount: number;
  /** Mean degree. */
  avgDegree: number;
  /** True when the graph is above the node budget and is drawn simplified. */
  simplified: boolean;
  /** Cache state, see {@link CacheState}. */
  cache: CacheState;
  /** Milliseconds from controller creation to the first painted frame, or `null`. */
  firstPaint: number | null;
  /** Last non-fatal error message, or `''`. */
  error: string;
  /** Fatal error message (graph is dead), or `''`. */
  fatal: string;
  /** The engine the controller was created with. */
  engine: Engine;
  /** True once the first frame has been emitted. */
  ready: boolean;
}

/* ============================================================
   Imperative API
   ============================================================ */

export interface SetFa2Options {
  /** Switch LinLog attraction on/off. Omit to leave unchanged. */
  linLog?: boolean;
  /** Repulsion thread count, 1..8. Omit to leave unchanged. */
  threads?: number;
  /** Gephi Strong Gravity. Omit to leave unchanged. */
  strongGravity?: boolean;
  /** Gephi Dissuade Hubs. Omit to leave unchanged. */
  dissuadeHubs?: boolean;
  /** Multi-threaded transport. Omit to leave unchanged. */
  transport?: Fa2Transport;
  /** Reheat temperature after the switch. Default `0.5`. */
  alpha?: number;
  /** Set `false` to change the force shape without reheating. */
  reheat?: boolean;
}

export interface Fa2State {
  linLog: boolean;
  threads: number;
  strongGravity: boolean;
  dissuadeHubs: boolean;
  transport: Fa2Transport;
}

export interface MemoryGraphApi {
  /** Fit the whole graph into the viewport. */
  fit(): void;
  /** Reheat the simulation. `alpha` defaults to `0.5`. */
  reheat(alpha?: number): void;
  /** Freeze the simulation. */
  pause(): void;
  /** Resume a paused simulation. */
  resume(): void;
  /** Switch force model on the live graph, keeping positions. */
  setEngine(engine: Engine, opts?: { alpha?: number }): void;
  /** FA2 only: flip LinLog / thread count / Gephi modes on the live graph, keeping positions. */
  setFa2(opts: SetFa2Options): Fa2State;
  /** Read the current FA2 state, or `null` before mount. */
  getFa2(): Fa2State | null;
  /** Replace the graph. Positions are recomputed. */
  load(nodes: GraphNode[], edges?: GraphEdge[]): void;
  /** Merge into the existing graph, keeping positions and easing new nodes in. */
  merge(nodes: GraphNode[], edges?: GraphEdge[]): void;
  /** Force a layout write to the cache now. */
  saveLayout(): void;
  /** Escape hatch: the underlying controller, or `null` before mount. */
  getController(): unknown | null;
}

/* ============================================================
   Return value
   ============================================================ */

/**
 * Minimal structural stand-in for React's RefObject, so these types compile
 * without @types/react installed. A real React.RefObject<HTMLDivElement> is
 * assignable to this, so consumers can pass it straight to `ref={}`.
 */
export interface RefObjectLike<T> {
  readonly current: T | null;
}

export interface UseMemoryGraphResult {
  /** Attach to the element that should host the canvas. */
  containerRef: RefObjectLike<HTMLDivElement>;
  /** Live status, throttled to `throttleMs`. */
  status: MemoryGraphStatus;
  /** Imperative controls. Stable identity across renders. */
  api: MemoryGraphApi;
}

/* ============================================================
   The hook
   ============================================================ */

export type UseMemoryGraph = (options?: UseMemoryGraphOptions) => UseMemoryGraphResult;

/* ============================================================
   Globals the script installs
   ============================================================ */

declare global {
  /** Installed by use-memory-graph.js. */
  const useMemoryGraph: UseMemoryGraph;

  /** Leak counters, for the demo's live panel. */
  const __graphStats: {
    workersSpawned: number;
    workersTerminated: number;
    workersAlive: number;
    listenersAdded: number;
    listenersRemoved: number;
    timersSet: number;
    timersCleared: number;
    rafsRequested: number;
    rafsCancelled: number;
    observersCreated: number;
    observersDisconnected: number;
  };

  /** Zero the leak counters. */
  function __graphStatsReset(): void;
}

/* React is a peer dependency. The hook's return value is structurally typed
   above (RefObjectLike), so no React types are needed to consume it. */
