// Return the same object for unchanged fast samples, allowing React to bail out.
export function mergeChangedReadings(current, incoming) {
  if (!incoming || !Object.keys(incoming).some(key => !Object.is(current[key], incoming[key]))) return current;
  return {...current,...incoming};
}
