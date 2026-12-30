/**
 * Offline unit converter for GridLaunch Universal Search.
 * Zero network calls, instant results for common length, weight, temperature, and data units.
 */

export interface UnitConversionResult {
  query: string;
  inputLabel: string;
  outputLabel: string;
}

const LENGTH_TO_METERS: Record<string, { factor: number; label: string }> = {
  mm: { factor: 0.001, label: 'mm' },
  cm: { factor: 0.01, label: 'cm' },
  m: { factor: 1, label: 'm' },
  km: { factor: 1000, label: 'km' },
  in: { factor: 0.0254, label: 'in' },
  ft: { factor: 0.3048, label: 'ft' },
  yd: { factor: 0.9144, label: 'yd' },
  mi: { factor: 1609.344, label: 'mi' },
};

const WEIGHT_TO_KG: Record<string, { factor: number; label: string }> = {
  g: { factor: 0.001, label: 'g' },
  kg: { factor: 1, label: 'kg' },
  oz: { factor: 0.0283495, label: 'oz' },
  lb: { factor: 0.453592, label: 'lb' },
  lbs: { factor: 0.453592, label: 'lb' },
};

const DATA_TO_MB: Record<string, { factor: number; label: string }> = {
  kb: { factor: 1 / 1024, label: 'KB' },
  mb: { factor: 1, label: 'MB' },
  gb: { factor: 1024, label: 'GB' },
  tb: { factor: 1024 * 1024, label: 'TB' },
};

export function evaluateUnitConversion(raw: string): UnitConversionResult | null {
  const cleaned = raw.trim().toLowerCase();
  const match = cleaned.match(/^(-?\d+(?:\.\d+)?)\s*([a-z]+)\s+(?:to|in)\s+([a-z]+)$/);
  if (!match) return null;

  const value = Number(match[1]);
  const from = match[2];
  const to = match[3];
  if (!Number.isFinite(value)) return null;

  // Temperature
  if ((from === 'c' || from === 'f' || from === 'k') && (to === 'c' || to === 'f' || to === 'k')) {
    let celsius = value;
    if (from === 'f') celsius = ((value - 32) * 5) / 9;
    if (from === 'k') celsius = value - 273.15;

    let result = celsius;
    if (to === 'f') result = (celsius * 9) / 5 + 32;
    if (to === 'k') result = celsius + 273.15;

    return {
      query: raw.trim(),
      inputLabel: `${value} °${from.toUpperCase()}`,
      outputLabel: `${formatNum(result)} °${to.toUpperCase()}`,
    };
  }

  // Length
  if (LENGTH_TO_METERS[from] && LENGTH_TO_METERS[to]) {
    const meters = value * LENGTH_TO_METERS[from].factor;
    const result = meters / LENGTH_TO_METERS[to].factor;
    return {
      query: raw.trim(),
      inputLabel: `${value} ${LENGTH_TO_METERS[from].label}`,
      outputLabel: `${formatNum(result)} ${LENGTH_TO_METERS[to].label}`,
    };
  }

  // Weight
  if (WEIGHT_TO_KG[from] && WEIGHT_TO_KG[to]) {
    const kg = value * WEIGHT_TO_KG[from].factor;
    const result = kg / WEIGHT_TO_KG[to].factor;
    return {
      query: raw.trim(),
      inputLabel: `${value} ${WEIGHT_TO_KG[from].label}`,
      outputLabel: `${formatNum(result)} ${WEIGHT_TO_KG[to].label}`,
    };
  }

  // Data size
  if (DATA_TO_MB[from] && DATA_TO_MB[to]) {
    const mb = value * DATA_TO_MB[from].factor;
    const result = mb / DATA_TO_MB[to].factor;
    return {
      query: raw.trim(),
      inputLabel: `${value} ${DATA_TO_MB[from].label}`,
      outputLabel: `${formatNum(result)} ${DATA_TO_MB[to].label}`,
    };
  }

  return null;
}

function formatNum(value: number): string {
  const rounded = Math.round(value * 1000) / 1000;
  return rounded.toLocaleString('en-US', { maximumFractionDigits: 3 });
}
