# Fuel station index

The Türkiye and Algeria station lists are derived from OpenStreetMap, © OpenStreetMap contributors, under the Open Database License (ODbL) 1.0.

- https://www.openstreetmap.org/copyright
- https://opendatacommons.org/licenses/odbl/1-0/
- https://download.geofabrik.de/europe/turkey/
- https://download.geofabrik.de/africa/algeria.html

Regenerate with Python and the osmium package using `python scripts/fuel_stations.py source.osm.pbf src/data/turkey.json` or the equivalent for Algeria. The stored fields are latitude, longitude, display label, diesel tag and whether opening_hours was 24/7. This list includes point features and approximate centres of mapped ways. Coverage, access, opening hours and fuel availability are unverified.
