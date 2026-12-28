export interface InstanceConfig {
  [key: string]: Instance;
}

export interface Instance {
  id: string;
  type: string;
  networkName: string;
  nodes: Record<string, InstanceNode>;
  info: InstanceInfo;
}

export interface InstanceNode {
  id: string;
  containerId: string;
  name: string;
  type: string;
  address: string;
  localhostName: string;
  localhostIp: string;
  alive: boolean;
  port: string;
  uiPort: string;
  agentPort: string;
  cpu: number;
  memory: number;
  disk: number;
}

export interface InstanceInfo {
  dataScatter: Record<string, InstanceDataScatter>;
  algorithmScatter: string[];
  distanceFunctionScatter: string[];
}

export type LabelCounts = Record<string, Record<string, number>>;

export interface InstanceDataScatter {
  strategyName: string;
  strategyParams?: string | null;
  distanceFunction?: string | null;
  seed?: number | null;
  labelCounts?: LabelCounts | null;
}

export type Health = 'starting' | 'ready' | 'not-responding';
