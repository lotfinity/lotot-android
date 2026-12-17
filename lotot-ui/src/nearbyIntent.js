// Only trigger a consent dialog, never share location automatically.
export const nearbyIntent=q=>/(?:\b(?:near me|nearby|nearest|closest|a9rab|akrab|a7rab|qrib|proche de moi|à proximité|le plus proche|en yakın|yakınımda)\b|أقرب|اقرب|بالقرب|قريب مني|وين قريب)/iu.test(String(q||''));
