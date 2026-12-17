import math
import unittest
from dataclasses import replace
from real_map_oracle import (Camera, Edge, OracleBlocked, Rect, Reference, choose_plan, evaluate)

SIDE=(20,110,230)
LAND=(235,230,212)
BLANK=(255,255,255)
OVERLAY=(0,255,0)
VIEW=640
A=Camera(0.0,0.0,4,256,VIEW,VIEW,Rect(0,0,VIEW,VIEW))
B=replace(A,zoom=5)
PIN=Reference("a"*40,"b"*64,"c"*64,4,5)

def geographic(dx,dy):
    # Independently define source geometry in world fractions at z4. Test
    # raster below uses analytic local lines, not the selector's anchors.
    s=4096
    lon=(dx/s)*360
    lat=math.degrees(math.atan(math.sinh(-2*math.pi*dy/s)))
    return lat,lon

def segment(key,center_y,x=-50):
    return Edge(key,geographic(x,center_y-38),geographic(x,center_y+38),SIDE,LAND,90)

EDGES=(segment("north",-40),segment("south",40))

def render_fixture(scale,*,blank=False,overlay=False,opaque=True):
    # Independent synthetic class mask. Its left and right sides are flat
    # colors even where no label/overlay exists. White is a negative frame.
    edge=VIEW//2-50*scale
    alpha=255 if opaque else 0
    row=((BLANK+(alpha,),)*VIEW if blank else ((SIDE+(alpha,),)*edge+(LAND+(alpha,),)*(VIEW-edge)))
    result=[row]*VIEW
    if overlay:
        for y in range(24):
            result[y]=(OVERLAY+(255,),)*24+row[24:]
    return tuple(result)

class RealMapOracleTest(unittest.TestCase):
    def run_eval(self,images,plan=None,**kwargs):
        plan=plan or choose_plan(PIN,A,B,EDGES)
        args=dict(captured_cameras=(A,B),receipt_plan_id=plan.key,local_draw_receipts=(6,11),
                  provenance=PIN,negative_blank_rgb=BLANK)
        args.update(kwargs)
        return evaluate(plan,images,**args)

    def test_positive_two_camera_frames_and_non_pixel_determinism(self):
        one=choose_plan(PIN,A,B,EDGES)
        two=choose_plan(PIN,A,B,tuple(reversed(EDGES)))
        self.assertEqual(one,two)
        self.assertEqual(len(set(one.chosen_edges)),2)
        self.assertEqual(self.run_eval((render_fixture(1,overlay=True),render_fixture(2,overlay=True)),plan=one),
                         "MATCH_PRECOMMITTED_TWO_FRAME_ARRAY_ORACLE")

    def test_blank_and_overlay_only_cannot_pass(self):
        self.assertEqual(self.run_eval((render_fixture(1,blank=True),render_fixture(2,blank=True))),
                         "FAIL_EXPECTED_INTERIOR_FEATURE_OR_NEGATIVE_CONTROL")
        self.assertEqual(self.run_eval((render_fixture(1,blank=True,overlay=True),render_fixture(2,blank=True,overlay=True))),
                         "FAIL_EXPECTED_INTERIOR_FEATURE_OR_NEGATIVE_CONTROL")

    def test_stale_zoom_old_frame_cannot_pass(self):
        self.assertEqual(self.run_eval((render_fixture(1),render_fixture(1))),
                         "FAIL_EXPECTED_INTERIOR_FEATURE_OR_NEGATIVE_CONTROL")

    def test_untrusted_theme_and_missing_fresh_draw_receipt_fail_closed(self):
        frames=(render_fixture(1),render_fixture(2))
        self.assertEqual(self.run_eval(frames,provenance=replace(PIN,theme_sha256="d"*64)),
                         "BLOCKED_CAMERA_REFERENCE_OR_PRECOMMIT_CHANGED")
        self.assertEqual(self.run_eval(frames,local_draw_receipts=(6,6)),
                         "BLOCKED_NO_TWO_LOCAL_DISPLAYED_DRAW_RECEIPTS")

    def test_camera_clamp_or_center_change_rejected_before_sampling(self):
        with self.assertRaisesRegex(OracleBlocked,"UNEXPECTED_CAMERA_CHANGE"):
            choose_plan(PIN,A,A,EDGES)
        with self.assertRaisesRegex(OracleBlocked,"UNEXPECTED_CAMERA_CHANGE"):
            choose_plan(PIN,A,replace(B,center_lon=1.0),EDGES)
        with self.assertRaisesRegex(OracleBlocked,"UNKNOWN_OR_CLAMPED_ZOOM"):
            choose_plan(replace(PIN,zoom_max=4),A,B,EDGES)

    def test_bad_margins_and_clipping_never_select_anchors(self):
        for cases in ((replace(A,overlays=(Rect(160,200,400,450),)),replace(B,overlays=(Rect(160,200,400,450),)),EDGES),
                      (replace(A,crop=Rect(247,220,500,500)),replace(B,crop=Rect(247,220,500,500)),EDGES),
                      (A,B,(segment("tile_edge_one",-40,x=-15),segment("tile_edge_two",40,x=-15)))):
            with self.assertRaisesRegex(OracleBlocked,"INCONCLUSIVE_NO_PREVALIDATED_TWO_NEIGHBORHOODS"):
                choose_plan(PIN,*cases)

    def test_single_feature_or_low_contrast_refuses_oracle(self):
        with self.assertRaises(OracleBlocked):
            choose_plan(PIN,A,B,(EDGES[0],))
        almost=replace(EDGES[1],positive_rgb=(100,100,100),negative_rgb=(111,111,113))
        with self.assertRaises(OracleBlocked):
            choose_plan(PIN,A,B,(EDGES[0],almost))

    def test_invalid_sample_and_malformed_bitmap_dimensions_are_blocked(self):
        self.assertEqual(self.run_eval((render_fixture(1,opaque=False),render_fixture(2))),
                         "BLOCKED_NON_OPAQUE_OR_INVALID_SAMPLE")
        self.assertEqual(self.run_eval((render_fixture(1)[:-1],render_fixture(2))),
                         "BLOCKED_CAPTURE_DIMENSIONS")

    def test_freeze_reference_identity_before_sampling(self):
        plan=choose_plan(PIN,A,B,EDGES)
        self.assertNotEqual(plan.key,choose_plan(replace(PIN,fixture_sha256="d"*64),A,B,EDGES).key)
        self.assertEqual(self.run_eval((render_fixture(1),render_fixture(2)),plan=plan,receipt_plan_id="uncommitted"),
                         "BLOCKED_CAMERA_REFERENCE_OR_PRECOMMIT_CHANGED")
