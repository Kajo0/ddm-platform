export interface ParamValue {
  value: string;
  meaning: string | null;
}

export interface ParamInfo {
  name: string;
  type: string;
  defaultValue: string | null;
  startValue: string | null;
  description: string;
  values: ParamValue[];
  onlyListed: boolean;
}

export const LABEL_COUNT = '${label-count}';
export const RANDOM_SEED = '${random-seed}';
export const ANY_LABEL = '${any-label}';
export const ATTRIBUTE = '${attribute}';
