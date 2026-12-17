// Remote dictionaries are data only; never execute downloaded content.
const placeholders = value => [...value.matchAll(/\{([A-Za-z0-9_]+)\}/g)].map(x=>x[1]).sort().join(',');
export function validateRemote(payload, bundled) {
  if (payload?.schema !== 1 || !/^[a-f0-9]{64}$/.test(payload.revision || '') || !payload.dictionaries) return null;
  const result = {};
  for (const locale of Object.keys(bundled)) {
    const candidate = payload.dictionaries[locale];
    if (!candidate || typeof candidate !== 'object' || Array.isArray(candidate)) return null;
    const clean = Object.create(null);
    for (const key of Object.keys(bundled.en)) {
      if (!Object.hasOwn(candidate,key)) continue;
      const value = candidate[key];
      if (typeof value !== 'string' || value.length > 12000 || placeholders(value) !== placeholders(bundled.en[key])) return null;
      clean[key] = value;
    }
    if (!Object.keys(clean).length) return null;
    result[locale] = clean;
  }
  return result;
}
