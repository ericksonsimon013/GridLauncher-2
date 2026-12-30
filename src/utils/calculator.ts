/**
 * Safe recursive-descent arithmetic parser for GridLaunch offline calculator.
 * Never invokes eval() or new Function().
 */

export interface CalculatorResult {
  expression: string;
  value: number;
  formatted: string;
}

const MAX_EXPRESSION_LENGTH = 120;

export function looksLikeMathExpression(raw: string): boolean {
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > MAX_EXPRESSION_LENGTH) return false;
  // Must contain at least one digit and only allowed math tokens
  if (!/\d/.test(trimmed)) return false;
  if (!/^[\d\s+\-*/×÷%^().a-zA-Z]+$/.test(trimmed)) return false;
  // Reject plain single numbers unless they contain operators or constants
  const hasOperator = /[+\-*/×÷%^()]/.test(trimmed) || /\bpi\b/i.test(trimmed);
  return hasOperator;
}

export function evaluateMathExpression(raw: string): CalculatorResult | null {
  const normalized = raw
    .trim()
    .replace(/×/g, '*')
    .replace(/÷/g, '/')
    .replace(/−/g, '-')
    .replace(/\bpi\b/gi, String(Math.PI));

  if (!normalized || normalized.length > MAX_EXPRESSION_LENGTH) return null;
  if (!looksLikeMathExpression(raw)) return null;

  let index = 0;

  const skipSpaces = () => {
    while (index < normalized.length && /\s/.test(normalized[index])) {
      index++;
    }
  };

  const parseExpression = (): number => {
    let left = parseTerm();
    while (true) {
      skipSpaces();
      const ch = normalized[index];
      if (ch === '+') {
        index++;
        left += parseTerm();
      } else if (ch === '-') {
        index++;
        left -= parseTerm();
      } else {
        break;
      }
    }
    return left;
  };

  const parseTerm = (): number => {
    let left = parsePower();
    while (true) {
      skipSpaces();
      const ch = normalized[index];
      if (ch === '*') {
        index++;
        left *= parsePower();
      } else if (ch === '/') {
        index++;
        const divisor = parsePower();
        if (divisor === 0) return NaN;
        left /= divisor;
      } else if (ch === '%') {
        index++;
        const divisor = parsePower();
        if (divisor === 0) return NaN;
        left %= divisor;
      } else {
        break;
      }
    }
    return left;
  };

  const parsePower = (): number => {
    const base = parseUnary();
    skipSpaces();
    if (normalized[index] === '^') {
      index++;
      const exponent = parsePower();
      return Math.pow(base, exponent);
    }
    return base;
  };

  const parseUnary = (): number => {
    skipSpaces();
    const ch = normalized[index];
    if (ch === '+') {
      index++;
      return parseUnary();
    }
    if (ch === '-') {
      index++;
      return -parseUnary();
    }
    return parsePrimary();
  };

  const parsePrimary = (): number => {
    skipSpaces();
    const ch = normalized[index];
    if (ch === '(') {
      index++;
      const inner = parseExpression();
      skipSpaces();
      if (normalized[index] !== ')') {
        return NaN;
      }
      index++;
      return inner;
    }

    // Parse numeric literal
    const start = index;
    let hasDot = false;
    while (index < normalized.length) {
      const c = normalized[index];
      if (c >= '0' && c <= '9') {
        index++;
      } else if (c === '.' && !hasDot) {
        hasDot = true;
        index++;
      } else {
        break;
      }
    }
    if (index === start) {
      return NaN;
    }
    return Number(normalized.slice(start, index));
  };

  try {
    const value = parseExpression();
    skipSpaces();
    if (index !== normalized.length || !Number.isFinite(value)) {
      return null;
    }
    const rounded = Math.round(value * 1e10) / 1e10;
    const formatted = Number.isInteger(rounded)
      ? rounded.toLocaleString('en-US')
      : rounded.toLocaleString('en-US', { maximumFractionDigits: 8 });
    return {
      expression: raw.trim(),
      value: rounded,
      formatted,
    };
  } catch {
    return null;
  }
}
