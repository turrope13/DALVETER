"""No I/O. Select fixed windows from decoded vectors, camera and static style only.

This is not a Mapsforge binary decoder or Android helper. The upstream caller
must independently certify private fixture provenance, exact style colors and
that no unmodeled geometry can occlude either side near each candidate edge.
"""
from dataclasses import dataclass
from hashlib import sha256
import json
import math
import re

RADIUS=3               # 7x7 sample, not an anti-aliased boundary pixel
SIDE_OFFSET=17
TILE_MARGIN=24
CROP_MARGIN=32
OVERLAY_MARGIN=24
MIN_EDGE_HALF=30
MIN_PAIR=48
MIN_STALE_SEPARATION=24
MIN_COLOR_LINF=60
TOLERANCE=12
N=49
NEEDED_MATCH=45        # ceil(.90 * 49)

class OracleBlocked(ValueError):
    pass

@dataclass(frozen=True)
class Rect:
    x0: int
    y0: int
    x1: int
    y1: int
    def valid(self):
        return (all(type(v) is int for v in (self.x0,self.y0,self.x1,self.y1))
                and self.x0<self.x1 and self.y0<self.y1)

@dataclass(frozen=True)
class Camera:
    center_lat: float
    center_lon: float
    zoom: int
    tile_size: int
    width: int
    height: int
    crop: Rect
    overlays: tuple=()
    rotation: float=0.0

@dataclass(frozen=True)
class Edge:
    key: str
    # Oriented geographic edge, signed side colors independently derived from
    # the fixed theme/rule for both cameras, and conservative clear-side room.
    start_lat_lon: tuple
    end_lat_lon: tuple
    positive_rgb: tuple
    negative_rgb: tuple
    clear_side_px: int

@dataclass(frozen=True)
class Reference:
    app_sha: str
    fixture_sha256: str
    theme_sha256: str
    zoom_min: int
    zoom_max: int
    crop_policy: str="offline-water-edge-v1"

@dataclass(frozen=True)
class Patch:
    x: int
    y: int
    rgb: tuple

@dataclass(frozen=True)
class FramePlan:
    camera: Camera
    foreground: tuple
    background: tuple
    stale: tuple

@dataclass(frozen=True)
class Plan:
    key: str
    reference: Reference
    chosen_edges: tuple
    frames: tuple

def _geo(lat,lon,z,tile):
    if not all(math.isfinite(x) for x in (lat,lon)) or not (-85 < lat < 85 and -180 < lon < 180):
        raise OracleBlocked("INVALID_OR_POLAR_COORDINATE")
    rad=math.radians(lat)
    size=tile*(1<<z)
    return (size*(lon+180)/360,size*(1-math.asinh(math.tan(rad))/math.pi)/2)

def _camera_valid(c):
    if (not all(type(y) is int for y in (c.zoom,c.tile_size,c.width,c.height)) or not 0<=c.zoom<=22
        or c.tile_size not in (128,256,512) or not 0<c.width<=4096 or not 0<c.height<=4096
        or c.rotation!=0 or not c.crop.valid()
        or not (0<=c.crop.x0<c.crop.x1<=c.width and 0<=c.crop.y0<c.crop.y1<=c.height)
        or len(c.overlays)>32 or not all(x.valid() for x in c.overlays)):
        raise OracleBlocked("UNSUPPORTED_CAMERA_OR_VISIBLE_CROP")
    _geo(c.center_lat,c.center_lon,c.zoom,c.tile_size)

def _project(latlon,c):
    gx,gy=_geo(*latlon,c.zoom,c.tile_size)
    cx,cy=_geo(c.center_lat,c.center_lon,c.zoom,c.tile_size)
    return gx-cx+c.width/2,gy-cy+c.height/2

def _rgb(c):
    return len(c)==3 and all(type(v) is int and 0<=v<=255 for v in c)

def _inside(x,y,c):
    rect=c.crop
    crop_room=min(x-rect.x0,y-rect.y0,rect.x1-1-x,rect.y1-1-y)-RADIUS
    mx,my=_geo(c.center_lat,c.center_lon,c.zoom,c.tile_size)
    gx=(x+mx-c.width/2)%c.tile_size
    gy=(y+my-c.height/2)%c.tile_size
    tile_room=min(gx,gy,c.tile_size-gx,c.tile_size-gy)-RADIUS
    if crop_room<CROP_MARGIN or tile_room<TILE_MARGIN:
        return -1
    best=min(crop_room-CROP_MARGIN,tile_room-TILE_MARGIN)
    for block in c.overlays:
        dx=max(block.x0-x,0,x-block.x1+1)
        dy=max(block.y0-y,0,y-block.y1+1)
        overlay_room=math.hypot(dx,dy)-math.sqrt(2)*RADIUS
        if overlay_room<OVERLAY_MARGIN:
            return -1
        best=min(best,overlay_room-OVERLAY_MARGIN)
    return best

def _one(e,c):
    a=_project(e.start_lat_lon,c)
    b=_project(e.end_lat_lon,c)
    dx,dy=b[0]-a[0],b[1]-a[1]
    ln=math.hypot(dx,dy)
    if ln<2*MIN_EDGE_HALF:
        return None
    cx,cy=(a[0]+b[0])/2,(a[1]+b[1])/2
    nx,ny=-dy/ln,dx/ln
    pos=Patch(round(cx+SIDE_OFFSET*nx),round(cy+SIDE_OFFSET*ny),e.positive_rgb)
    neg=Patch(round(cx-SIDE_OFFSET*nx),round(cy-SIDE_OFFSET*ny),e.negative_rgb)
    room=min(_inside(pos.x,pos.y,c),_inside(neg.x,neg.y,c))
    return (pos,neg,(cx,cy),(nx,ny),room,ln,(dx/ln,dy/ln)) if room>=0 else None

def _stale(old,new,c,e):
    old_pos=old[0]
    new_pos=new[0]
    cq=new[2]; nx,ny=new[3]
    if math.hypot(old_pos.x-new_pos.x,old_pos.y-new_pos.y)<MIN_STALE_SEPARATION:
        return None
    side=(old_pos.x-cq[0])*nx+(old_pos.y-cq[1])*ny
    tangent=(old_pos.x-cq[0])*new[6][0]+(old_pos.y-cq[1])*new[6][1]
    # The stale point must now live on the certified opposite side, not near extension of the segment.
    if not (-e.clear_side_px+RADIUS<=side<=-12-RADIUS and abs(tangent)+MIN_EDGE_HALF<=new[5]/2):
        return None
    room=_inside(old_pos.x,old_pos.y,c)
    return (Patch(old_pos.x,old_pos.y,e.negative_rgb),room) if room>=0 else None

def _hash_valid(value,n):
    return type(value) is str and bool(re.fullmatch("[0-9a-f]{"+str(n)+"}",value))

def choose_plan(reference, first, second, decoded_edges):
    # This entry point has no bitmap/pixel/image/callback inputs. Freeze digest before captures exist.
    if not (_hash_valid(reference.app_sha,40) and _hash_valid(reference.fixture_sha256,64)
            and _hash_valid(reference.theme_sha256,64) and reference.crop_policy=="offline-water-edge-v1"):
        raise OracleBlocked("REFERENCE_DIGESTS_UNCONFIRMED")
    for c in (first,second):
        _camera_valid(c)
    if not (0<=reference.zoom_min<=first.zoom<=reference.zoom_max<=22 and reference.zoom_min<reference.zoom_max):
        raise OracleBlocked("UNKNOWN_OR_CLAMPED_ZOOM")
    target=first.zoom+1 if first.zoom<reference.zoom_max else first.zoom-1
    if ((first.center_lat,first.center_lon,first.width,first.height,first.tile_size,first.crop,first.overlays)
        !=(second.center_lat,second.center_lon,second.width,second.height,second.tile_size,second.crop,second.overlays)
        or second.zoom!=target):
        raise OracleBlocked("UNEXPECTED_CAMERA_CHANGE")
    edges=tuple(decoded_edges)
    if len(edges)>64:
        raise OracleBlocked("VECTOR_CANDIDATE_LIMIT")
    if not all(re.fullmatch(r"[a-z0-9_-]{1,64}",e.key) for e in edges) or len({e.key for e in edges})!=len(edges):
        raise OracleBlocked("MISSING_UNIQUE_EDGE_PROVENANCE")
    usable=[]
    for e in edges:
        if not (_rgb(e.positive_rgb) and _rgb(e.negative_rgb)) or not SIDE_OFFSET+RADIUS<e.clear_side_px<=224:
            continue
        if max(abs(x-y) for x,y in zip(e.positive_rgb,e.negative_rgb))<MIN_COLOR_LINF:
            continue
        one,two=_one(e,first),_one(e,second)
        if one is None or two is None:
            continue
        old_control=_stale(one,two,second,e)
        if old_control is None:
            continue
        if math.dist(one[2],two[2])<MIN_STALE_SEPARATION:
            continue
        usable.append((min(one[4],two[4],old_control[1]),e.key,one,two,old_control[0]))
    usable.sort(key=lambda u:(-u[0],u[1]))
    for i,x in enumerate(usable):
        for y in usable[i+1:]:
            if min(math.dist(x[k][2],y[k][2]) for k in (2,3))<MIN_PAIR:
                continue
            # Pick the first ranked pair with distinct, widely separated neighborhoods.
            f1=FramePlan(first,(x[2][0],y[2][0]),(x[2][1],y[2][1]),())
            f2=FramePlan(second,(x[3][0],y[3][0]),(x[3][1],y[3][1]),(x[4],y[4]))
            key=sha256(json.dumps([reference.__dict__,x[1],y[1],first.__dict__,second.__dict__,
                    [p.__dict__ for frame in (f1,f2) for p in frame.foreground+frame.background+frame.stale]],
                    default=lambda a:a.__dict__,sort_keys=True,separators=(",",":")).encode()).hexdigest()
            return Plan(key,reference,(x[1],y[1]),(f1,f2))
    raise OracleBlocked("INCONCLUSIVE_NO_PREVALIDATED_TWO_NEIGHBORHOODS")

def evaluate(plan,current_frames,captured_cameras,receipt_plan_id,local_draw_receipts,provenance,negative_blank_rgb):
    """Array-only checks post-plan. Caller must independently verify actual renderer receipts."""
    if plan.key!=receipt_plan_id or provenance!=plan.reference or tuple(captured_cameras)!=tuple(p.camera for p in plan.frames):
        return "BLOCKED_CAMERA_REFERENCE_OR_PRECOMMIT_CHANGED"
    if (not isinstance(local_draw_receipts,tuple) or len(local_draw_receipts)!=2 or
        not all(type(n) is int and n>0 for n in local_draw_receipts) or local_draw_receipts[1]<=local_draw_receipts[0]):
        return "BLOCKED_NO_TWO_LOCAL_DISPLAYED_DRAW_RECEIPTS"
    if not _rgb(negative_blank_rgb) or len(current_frames)!=2:
        return "BLOCKED_MISSING_NEGATIVE_CONTROL"
    for p in (p for f in plan.frames for p in f.foreground):
        if max(abs(a-b) for a,b in zip(p.rgb,negative_blank_rgb))<=2*TOLERANCE:
            return "BLOCKED_BLANK_COLOR_NOT_DISTINCT"
    for f,raster in zip(plan.frames,current_frames):
        if len(raster)!=f.camera.height or any(len(row)!=f.camera.width for row in raster):
            return "BLOCKED_CAPTURE_DIMENSIONS"
        for p in f.foreground+f.background+f.stale:
            matches=0
            for y in range(p.y-RADIUS,p.y+RADIUS+1):
                for x in range(p.x-RADIUS,p.x+RADIUS+1):
                    sample=raster[y][x]
                    if sample is None or len(sample)!=4 or sample[3]!=255 or not _rgb(sample[:3]):
                        return "BLOCKED_NON_OPAQUE_OR_INVALID_SAMPLE"
                    matches+=all(abs(a-b)<=TOLERANCE for a,b in zip(sample,p.rgb))
            if matches<NEEDED_MATCH:
                return "FAIL_EXPECTED_INTERIOR_FEATURE_OR_NEGATIVE_CONTROL"
    return "MATCH_PRECOMMITTED_TWO_FRAME_ARRAY_ORACLE"
