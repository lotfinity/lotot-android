"""Create the on-device ODbL station list from Geofabrik PBFs with pyosmium."""
import sys,json,osmium as osm
from pathlib import Path

def extract(path):
    rows=[]
    ways=[]
    refs=set()
    for item in osm.FileProcessor(path).with_filter(osm.filter.TagFilter(('amenity','fuel'))):
        tags=item.tags
        if tags.get('access') in ('private','no','customers_only','military') or tags.get('motor_vehicle')=='no':continue
        if tags.get('fuel:diesel')=='no' and tags.get('fuel:octane_95')=='no':continue
        name=' '.join((tags.get('name') or tags.get('brand') or tags.get('operator') or '').split())[:70]
        tail=[name,tags.get('fuel:diesel',''),tags.get('opening_hours')=='24/7']
        if item.is_node() and item.location.valid():
            rows.append([round(item.location.lat,5),round(item.location.lon,5),*tail])
        elif item.is_way() and len(item.nodes)>1:
            ids=set(n.ref for n in item.nodes)
            ways.append((ids,tail));refs.update(ids)
    print(path,len(rows),len(ways),flush=True)
    coords={}
    for n in osm.FileProcessor(path,osm.osm.NODE).with_filter(osm.filter.IdFilter(list(refs))):
        if n.location.valid():coords[n.id]=(n.location.lat,n.location.lon)
    for ids,tail in ways:
        points=[coords[i] for i in ids if i in coords]
        if len(points)==len(ids):
            rows.append([*[round(sum(x)/len(x),5) for x in zip(*points)],*tail])
    return sorted(rows)

if __name__=='__main__':
    target=Path(sys.argv[2])
    rows=extract(sys.argv[1])
    assert len(rows)>100
    target.write_text(json.dumps(rows,ensure_ascii=False,separators=(',',':')))
    print(target,len(rows))
