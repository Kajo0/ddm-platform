export interface Param {
  name: string;
  value: string;
  own?: boolean;
}

export function valuesOf(params: Param[]): Record<string, string> {
  return Object.fromEntries(params.filter(({name}) => name.trim()).map(({name, value}) => [name.trim(), value]));
}

export function toJson(params: Param[]): string {
  return JSON.stringify(Object.fromEntries(params
    .filter(param => param.name.trim() && param.value !== '')
    .map(param => [param.name.trim(), param.value])), null, 2);
}

export function parseParams(text: string): { params?: Param[]; error?: string } {
  let json: unknown;
  try {
    json = JSON.parse(text);
  } catch (e) {
    return {error: `This is not valid JSON: ${(e as Error).message}`};
  }
  if (typeof json !== 'object' || json === null || Array.isArray(json)) {
    return {error: 'Write one JSON object, for example {"groups": "3"}.'};
  }
  const entries = Object.entries(json);
  const nested = entries.find(([, value]) => typeof value === 'object');
  if (nested) {
    return {error: `The value of "${nested[0]}" must be text, a number, true or false.`};
  }
  return {params: entries.map(([name, value]) => ({name, value: String(value)}))};
}
