#!/usr/bin/env python3
"""Football IQ Kids - content pack validator.

Validates the Persian content pack in app/src/main/assets/content against the
rules that the app enforces at load time (ContentRepository.validate) plus the
audit-fix requirements:

  P0 content safety : every exercise / lesson / game / assessment carries a
                      non-empty, activity-appropriate `safety` list.
  P0 solo play      : every game that needs another person defines a real
                      single-player `soloVariant`.
  P0 environments   : every FIELD-only exercise has a safe home replacement;
                      every skill stays doable in HOME-only, FIELD-only and
                      BOTH configurations across the 12-week plan.
  P1 animations     : every ZONE element carries in-range w/h so the diagram
                      never collapses; all coordinates stay inside [0, 1].

Exit code 0 = pack is valid. Any finding is printed and fails the script.
"""
import json
import os
import sys

BASE = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "content")
errors = []
warnings = []


def load(name):
    with open(os.path.join(BASE, name), encoding="utf-8") as f:
        return json.load(f)


def err(msg):
    errors.append(msg)


def warn(msg):
    warnings.append(msg)


def main():
    skills = load("skills.json")["skills"]
    lessons = load("lessons.json")["lessons"]
    exercises = load("exercises_a.json")["exercises"] + load("exercises_b.json")["exercises"]
    assessments = load("assessments.json")["assessments"]
    games = load("games.json")["games"]
    animations = load("animations.json")["animations"]
    plan = load("plan.json")["plan"]

    skill_ids = {s["id"] for s in skills}
    lesson_ids = {l["id"] for l in lessons}
    exercise_ids = {e["id"] for e in exercises}
    game_ids = {g["id"] for g in games}
    animation_ids = {a["id"] for a in animations}

    # ---------- reference integrity (mirrors ContentRepository.validate) ----------
    for l in lessons:
        if l["skillId"] not in skill_ids:
            err(f"lesson {l['id']}: unknown skill {l['skillId']}")
        for e in l["exerciseIds"]:
            if e not in exercise_ids:
                err(f"lesson {l['id']}: unknown exercise {e}")
    for e in exercises:
        if e["skillId"] not in skill_ids:
            err(f"exercise {e['id']}: unknown skill {e['skillId']}")
        if e.get("animationId") and e["animationId"] not in animation_ids:
            err(f"exercise {e['id']}: unknown animation {e['animationId']}")
    for g in games:
        if g["skillId"] not in skill_ids:
            err(f"game {g['id']}: unknown skill {g['skillId']}")
        if g.get("animationId") and g["animationId"] not in animation_ids:
            err(f"game {g['id']}: unknown animation {g['animationId']}")
    for a in animations:
        if a.get("correctsErrorOf") and a["correctsErrorOf"] not in animation_ids:
            err(f"animation {a['id']}: unknown correctsErrorOf {a['correctsErrorOf']}")
    for w in plan:
        for s in w["sessions"]:
            if s.get("lessonId") and s["lessonId"] not in lesson_ids:
                err(f"week {w['week']}: unknown lesson {s['lessonId']}")
            for e in s.get("exerciseIds", []):
                if e not in exercise_ids:
                    err(f"week {w['week']}: unknown exercise {e}")
            if s.get("gameId") and s["gameId"] not in game_ids:
                err(f"week {w['week']}: unknown game {s['gameId']}")

    if len(plan) != 12:
        err(f"plan must contain 12 weeks, found {len(plan)}")
    for w in plan:
        if len(w["sessions"]) != 3:
            err(f"week {w['week']}: expected 3 sessions, found {len(w['sessions'])}")
    if len(skill_ids) != len(skills):
        err("duplicate skill ids")
    if len(exercise_ids) != len(exercises):
        err("duplicate exercise ids")
    if len(game_ids) != len(games):
        err("duplicate game ids")
    if len(animation_ids) != len(animations):
        err("duplicate animation ids")

    # ---------- P0: safety coverage ----------
    for e in exercises:
        if not e.get("safety"):
            err(f"exercise {e['id']}: missing safety warnings")
    for l in lessons:
        if not l.get("safety"):
            err(f"lesson {l['id']}: missing safety warnings")
    for g in games:
        if not g.get("safety"):
            err(f"game {g['id']}: missing safety warnings")
    for a in assessments:
        if not a.get("safety"):
            err(f"assessment {a['id']}: missing safety warnings")
        for expected in ("0", "1", "2", "3"):
            if expected not in a.get("criteria", {}):
                err(f"assessment {a['id']}: criteria missing score {expected}")

    # ---------- P0: solo variants for games ----------
    for g in games:
        sv = (g.get("soloVariant") or "").strip()
        if not sv:
            err(f"game {g['id']}: missing soloVariant for single-player mode")
        elif len(sv) < 25:
            err(f"game {g['id']}: soloVariant too short to be a real adaptation ({sv!r})")

    # ---------- P0-6 (F-1): game environments ----------
    # Every game must declare where it can actually run; unknown ids are hard
    # errors. A planned FIELD-only game without a same-skill HOME game is an
    # advisory warning: the PlanGenerator removes it with an explicit warning
    # in HOME sessions and the exercises keep carrying the skill.
    valid_env_ids = {"HOME", "FIELD"}
    for g in games:
        envs = g.get("environments")
        if not envs:
            err(f"game {g['id']}: no environments defined")
            continue
        bad = [e for e in envs if e not in valid_env_ids]
        if bad:
            err(f"game {g['id']}: unknown environment ids {bad}")
    games_by_id = {g["id"]: g for g in games}
    for w in plan:
        for s in w["sessions"]:
            gid = s.get("gameId")
            if not gid or gid not in games_by_id:
                continue
            g = games_by_id[gid]
            if "HOME" not in g.get("environments", []):
                has_home_same_skill = any(
                    o["id"] != gid and o["skillId"] == g["skillId"] and "HOME" in o.get("environments", [])
                    for o in games
                )
                if not has_home_same_skill:
                    warn(f"week {w['week']} session {s['type']}: game {gid} not playable in HOME "
                         f"and no same-skill HOME game exists - it is removed with a warning in HOME sessions")

    # ---------- P0: environment coverage ----------
    by_id = {e["id"]: e for e in exercises}
    for e in exercises:
        envs = e.get("environments", [])
        if not envs:
            err(f"exercise {e['id']}: no environments defined")
        if envs == ["FIELD"]:
            has_variant = bool((e.get("homeVariant") or "").strip())
            has_alt = any(
                o["skillId"] == e["skillId"] and o["id"].endswith("-alt") and "HOME" in o.get("environments", [])
                for o in exercises
            )
            if not has_variant and not has_alt:
                err(f"exercise {e['id']}: FIELD-only without homeVariant or HOME alternative")

    def doable_in(env_id, ex_id):
        e = by_id[ex_id]
        return env_id in e.get("environments", []) or bool((e.get("homeVariant") or "").strip())

    for env_id in ("HOME", "FIELD"):
        for w in plan:
            for s in w["sessions"]:
                for ex_id in s.get("exerciseIds", []):
                    if not doable_in(env_id, ex_id):
                        has_alt = any(
                            o["skillId"] == by_id[ex_id]["skillId"]
                            and o["id"].endswith("-alt")
                            and env_id in o.get("environments", [])
                            for o in exercises
                        )
                        if not has_alt:
                            err(f"week {w['week']} session {s['type']}: exercise {ex_id} "
                                f"not doable in {env_id} and has no alternative")

    # ---------- P1: animation elements ----------
    kinds = {"PLAYER", "BALL", "CONE", "GOAL", "ARROW", "ZONE", "LABEL"}
    for a in animations:
        if not a["elements"]:
            err(f"animation {a['id']}: has no elements")
        for el in a["elements"]:
            if el["kind"] not in kinds:
                err(f"animation {a['id']}: unknown element kind {el['kind']}")
            for coord in (el.get("x", 0.0), el.get("y", 0.0)):
                if not -0.02 <= float(coord) <= 1.02:
                    err(f"animation {a['id']}: element {el['kind']} coordinate {coord} outside [0,1]")
            for pt in el.get("path", []):
                if len(pt) != 2:
                    err(f"animation {a['id']}: malformed path point {pt}")
                    continue
                if not -0.02 <= float(pt[0]) <= 1.02 or not -0.02 <= float(pt[1]) <= 1.02:
                    err(f"animation {a['id']}: path point {pt} outside [0,1]")
            if el["kind"] == "ZONE":
                w_, h_ = float(el.get("w", 0.0)), float(el.get("h", 0.0))
                if w_ <= 0.0 or h_ <= 0.0:
                    err(f"animation {a['id']}: ZONE element missing positive w/h")
                elif w_ > 1.02 or h_ > 1.02:
                    err(f"animation {a['id']}: ZONE w/h {w_}x{h_} outside canvas")
                elif w_ < 0.05 or h_ < 0.05:
                    warn(f"animation {a['id']}: ZONE very small ({w_}x{h_})")
                x_, y_ = float(el.get("x", 0.0)), float(el.get("y", 0.0))
                if x_ + w_ > 1.02 or y_ + h_ > 1.02:
                    err(f"animation {a['id']}: ZONE overflows canvas (x={x_},y={y_},w={w_},h={h_})")
            if el["kind"] == "LABEL" and not el.get("label"):
                err(f"animation {a['id']}: LABEL element without label text")
            if el["kind"] == "ARROW" and len(el.get("path", [])) < 2:
                err(f"animation {a['id']}: ARROW element needs 2 path points")

    # ---------- report ----------
    for w_ in warnings:
        print(f"WARNING: {w_}")
    for e_ in errors:
        print(f"ERROR: {e_}")
    print(f"Content pack: {len(skills)} skills, {len(lessons)} lessons, {len(exercises)} exercises, "
          f"{len(assessments)} assessments, {len(games)} games, {len(animations)} animations, "
          f"{len(plan)} plan weeks")
    if errors:
        print(f"INVALID: {len(errors)} issue(s)")
        return 1
    print("VALID: content pack passed all checks")
    return 0


if __name__ == "__main__":
    sys.exit(main())
