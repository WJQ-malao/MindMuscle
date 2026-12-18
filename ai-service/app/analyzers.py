import math
from dataclasses import dataclass
from typing import Any

import cv2
import mediapipe as mp
import numpy as np
from mediapipe.tasks import python as mp_python
from mediapipe.tasks.python import vision

MODEL_PATH = "/app/models/pose_landmarker_full.task"
JOINTS = {
    "ELBOW": (11, 13, 15),
    "SHOULDER": (23, 11, 13),
    "HIP": (11, 23, 25),
    "KNEE": (23, 25, 27),
    "ANKLE": (25, 27, 31),
}
LANDMARKS = {"WRIST": 15, "HIP": 23, "KNEE": 25, "ANKLE": 27}
RULE_METRICS = {
    "minAngle", "maxAngle", "angleRange", "bodyAngle", "leftRightAngleDiff",
    "durationSeconds", "maxValue", "minValue", "valueRange", "maxDisplacement", "sequenceError",
}
OPERATORS = {">", ">=", "<", "<="}
ALGORITHMS = {
    "JOINT_ANGLE_CYCLE", "OPEN_CLOSE_CYCLE", "HOLD_DURATION", "ROTATION_CYCLE",
    "ALTERNATING_CYCLE", "STEP_CYCLE", "DISPLACEMENT_CYCLE",
}
ANGLE_METRICS = {"minAngle", "maxAngle", "angleRange", "bodyAngle", "leftRightAngleDiff", "durationSeconds"}
VALUE_METRICS = {"maxValue", "minValue", "valueRange", "durationSeconds"}


@dataclass
class Rep:
    invalid_reasons: list[str]
    metric: float
    metrics: dict[str, float | None]
    deduction: float


def point(landmarks: Any, index: int) -> tuple[float, float, float, float]:
    landmark = landmarks[index]
    return landmark.x, landmark.y, landmark.z, landmark.visibility


def angle(a: tuple[float, ...], b: tuple[float, ...], c: tuple[float, ...]) -> float:
    first = np.array([a[0] - b[0], a[1] - b[1]], dtype=float)
    second = np.array([c[0] - b[0], c[1] - b[1]], dtype=float)
    denominator = float(np.linalg.norm(first) * np.linalg.norm(second))
    if denominator < 1e-8:
        return 180.0
    cosine = float(np.clip(np.dot(first, second) / denominator, -1.0, 1.0))
    return math.degrees(math.acos(cosine))


def distance(a: tuple[float, ...], b: tuple[float, ...]) -> float:
    return math.hypot(a[0] - b[0], a[1] - b[1])


def reliable_side(landmarks: Any, indices: tuple[int, int, int]) -> tuple[int, int, int] | None:
    left = tuple(point(landmarks, index) for index in indices)
    right = tuple(point(landmarks, index + 1) for index in indices)
    left_score = sum(item[3] for item in left)
    right_score = sum(item[3] for item in right)
    if max(left_score, right_score) < 1.8:
        return None
    return indices if left_score >= right_score else tuple(index + 1 for index in indices)


def number(config: dict[str, Any], key: str, minimum: float, maximum: float) -> float:
    value = config.get(key)
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
        raise ValueError(f"参数 {key} 必须是有效数字")
    if not minimum <= value <= maximum:
        raise ValueError(f"参数 {key} 必须在 {minimum} 到 {maximum} 之间")
    return float(value)


def validate_rules(rules: Any) -> list[dict[str, Any]]:
    if not isinstance(rules, list) or len(rules) > 20:
        raise ValueError("错误规则必须是不超过 20 条的数组")
    validated = []
    for rule in rules:
        if not isinstance(rule, dict):
            raise ValueError("错误规则格式不正确")
        metric = rule.get("metric")
        operator = rule.get("operator")
        message = rule.get("message")
        if metric not in RULE_METRICS or operator not in OPERATORS:
            raise ValueError("错误规则包含不支持的指标或比较方式")
        if not isinstance(message, str) or not message.strip() or len(message.strip()) > 100:
            raise ValueError("错误提示不能为空且不能超过 100 字")
        threshold = number(rule, "threshold", -1000, 1000)
        deduct = number(rule, "deduct", 0, 100)
        validated.append({
            "metric": metric,
            "operator": operator,
            "threshold": threshold,
            "message": message.strip(),
            "deduct": deduct,
        })
    return validated


def validate_config(config: Any, exercise: str) -> dict[str, Any]:
    if not isinstance(config, dict) or config.get("exercise") != exercise:
        raise ValueError("动作配置与请求动作不一致")
    algorithm = config.get("algorithm")
    if algorithm not in ALGORITHMS:
        raise ValueError("当前动作配置使用了不支持的算法")
    params = config.get("params")
    if not isinstance(params, dict):
        raise ValueError("动作配置缺少算法参数")
    rules = validate_rules(config.get("rules"))
    allowed_metrics = set(VALUE_METRICS)
    if algorithm in {"JOINT_ANGLE_CYCLE", "ALTERNATING_CYCLE"}:
        allowed_metrics = set(ANGLE_METRICS)
    if algorithm in {"ALTERNATING_CYCLE", "ROTATION_CYCLE", "STEP_CYCLE"}:
        allowed_metrics.add("sequenceError")
    if algorithm in {"DISPLACEMENT_CYCLE", "STEP_CYCLE"}:
        allowed_metrics.add("maxDisplacement")
    if any(rule["metric"] not in allowed_metrics for rule in rules):
        raise ValueError("错误规则包含当前算法不支持的指标")
    if algorithm in {"JOINT_ANGLE_CYCLE", "ALTERNATING_CYCLE"}:
        if params.get("joint") not in JOINTS:
            raise ValueError("关节算法需要有效的检测关节")
        if params.get("direction") not in {"DECREASE_INCREASE", "INCREASE_DECREASE"}:
            raise ValueError("关节算法的动作方向不正确")
        enter = number(params, "enterThreshold", 0, 180)
        exit_value = number(params, "exitThreshold", 0, 180)
        if params["direction"] == "DECREASE_INCREASE" and enter >= exit_value:
            raise ValueError("下降进入阈值必须小于回升完成阈值")
        if params["direction"] == "INCREASE_DECREASE" and enter <= exit_value:
            raise ValueError("上升进入阈值必须大于回落完成阈值")
        number(params, "minFrames", 1, 100)
    elif algorithm == "OPEN_CLOSE_CYCLE":
        open_threshold = number(params, "openThreshold", 0, 20)
        close_threshold = number(params, "closeThreshold", 0, 20)
        if open_threshold <= close_threshold:
            raise ValueError("展开阈值必须大于收回阈值")
        number(params, "wristAboveShoulderMargin", 0, 1)
        number(params, "minFrames", 1, 100)
    elif algorithm == "HOLD_DURATION":
        target_min = number(params, "targetMin", 0, 180)
        target_max = number(params, "targetMax", 0, 180)
        if target_min >= target_max:
            raise ValueError("保持姿势的最小角度必须小于最大角度")
        number(params, "minHoldSeconds", 0.1, 10)
    elif algorithm == "ROTATION_CYCLE":
        enter = number(params, "enterThreshold", 0.001, 5)
        exit_value = number(params, "exitThreshold", 0, 5)
        if enter <= exit_value:
            raise ValueError("旋转进入阈值必须大于回正阈值")
        number(params, "minFrames", 1, 100)
    elif algorithm == "DISPLACEMENT_CYCLE":
        if params.get("landmark") not in LANDMARKS:
            raise ValueError("位移算法需要有效的跟踪部位")
        if params.get("direction") not in {"UP_DOWN", "DOWN_UP"}:
            raise ValueError("位移算法的动作方向不正确")
        enter = number(params, "enterDisplacement", 0.001, 1)
        exit_value = number(params, "exitDisplacement", 0, 1)
        if enter <= exit_value:
            raise ValueError("位移进入阈值必须大于复位阈值")
        number(params, "minFrames", 1, 100)
    else:
        if params.get("mode") not in {"ALTERNATING", "SIMULTANEOUS"}:
            raise ValueError("脚步算法需要交替或同步模式")
        enter = number(params, "enterHeight", 0.001, 1)
        exit_value = number(params, "exitHeight", 0, 1)
        if enter <= exit_value:
            raise ValueError("抬脚进入阈值必须大于落脚复位阈值")
        number(params, "minFrames", 1, 100)
        number(params, "minIntervalSeconds", 0, 10)
    name = config.get("exerciseName")
    if not isinstance(name, str) or not name.strip() or len(name.strip()) > 100:
        raise ValueError("动作配置缺少有效的动作名称")
    validate_rule_reachability(algorithm, params, rules)
    return {**config, "exerciseName": name.strip(), "params": params, "rules": rules}


def validate_rule_reachability(algorithm: str, params: dict[str, Any], rules: list[dict[str, Any]]) -> None:
    for rule in rules:
        metric = rule["metric"]
        operator = rule["operator"]
        threshold = rule["threshold"]
        if (algorithm == "OPEN_CLOSE_CYCLE" and metric == "maxValue" and operator in {"<", "<="}
                and threshold <= params["openThreshold"]):
            raise ValueError("展开不足阈值必须大于展开进入阈值，否则规则无法触发")
        if algorithm not in {"JOINT_ANGLE_CYCLE", "ALTERNATING_CYCLE"}:
            continue
        enter = params["enterThreshold"]
        exit_value = params["exitThreshold"]
        if params["direction"] == "DECREASE_INCREASE":
            if metric == "minAngle" and operator in {">", ">="} and threshold >= enter:
                raise ValueError("下降不足阈值必须小于进入阈值，否则不完整动作无法被记录")
            if metric == "maxAngle" and operator in {"<", "<="} and threshold <= exit_value:
                raise ValueError("伸展不足阈值必须大于完成阈值，否则规则无法触发")
        else:
            if metric == "maxAngle" and operator in {"<", "<="} and threshold <= enter:
                raise ValueError("上升不足阈值必须大于进入阈值，否则不完整动作无法被记录")
            if metric == "minAngle" and operator in {">", ">="} and threshold >= exit_value:
                raise ValueError("回落不足阈值必须小于完成阈值，否则规则无法触发")


def compare(value: float, operator: str, threshold: float) -> bool:
    if operator == ">":
        return value > threshold
    if operator == ">=":
        return value >= threshold
    if operator == "<":
        return value < threshold
    return value <= threshold


def apply_rules(values: dict[str, float | None], rules: list[dict[str, Any]]) -> tuple[list[str], float]:
    reasons = []
    deduction = 0.0
    for rule in rules:
        value = values.get(rule["metric"])
        if value is not None and math.isfinite(value) and compare(value, rule["operator"], rule["threshold"]):
            reasons.append(rule["message"])
            deduction += rule["deduct"]
    return reasons, deduction


def rounded_metrics(values: dict[str, Any]) -> dict[str, Any]:
    return {
        key: round(value, 3) if isinstance(value, (int, float)) and math.isfinite(value) else value
        for key, value in values.items()
    }


def result(config: dict[str, Any], reps: list[Rep], duration: float, frames: int,
           metrics: dict[str, Any]) -> dict[str, Any]:
    total = len(reps)
    valid = sum(not rep.invalid_reasons for rep in reps)
    error_counts: dict[str, int] = {}
    for rep in reps:
        for reason in rep.invalid_reasons:
            error_counts[reason] = error_counts.get(reason, 0) + 1
    errors = [{"type": name, "count": count} for name, count in error_counts.items()]
    if total == 0:
        errors.append({"type": "未检测到完整动作，请按推荐角度重新拍摄", "count": 0})
    score = max(0, round(100 - sum(rep.deduction for rep in reps) / total)) if total else 0
    metrics = {
        **metrics,
        "repetitions": [
            {"index": index, "metrics": rounded_metrics(rep.metrics), "errors": rep.invalid_reasons}
            for index, rep in enumerate(reps, start=1)
        ],
        "recommendedView": config.get("recommendedView"),
    }
    return {
        "exercise": config["exercise"],
        "exerciseName": config["exerciseName"],
        "totalReps": total,
        "validReps": valid,
        "score": score,
        "errors": errors,
        "durationSeconds": round(duration, 2),
        "framesAnalyzed": frames,
        "metrics": metrics,
        "model": "MediaPipe Pose Landmarker Full",
        "ruleVersion": str(config.get("ruleVersion", "1")),
    }


def analyze_joint_cycle(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    rules = config["rules"]
    indices = JOINTS[params["joint"]]
    direction = params["direction"]
    enter_threshold = params["enterThreshold"]
    exit_threshold = params["exitThreshold"]
    min_frames = round(params["minFrames"])
    needs_body_angle = any(rule["metric"] == "bodyAngle" for rule in rules)
    needs_symmetry = any(rule["metric"] == "leftRightAngleDiff" for rule in rules)
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    reps: list[Rep] = []
    current: dict[str, Any] | None = None
    extremes: list[float] = []

    for landmarks in frames:
        side = reliable_side(landmarks, indices)
        if side is None:
            continue
        first, middle, last = (point(landmarks, index) for index in side)
        current_angle = angle(first, middle, last)
        body_angle = None
        if needs_body_angle:
            body_side = reliable_side(landmarks, (11, 23, 27))
            if body_side is not None:
                body_angle = angle(*(point(landmarks, index) for index in body_side))
        symmetry = None
        if needs_symmetry:
            left = tuple(point(landmarks, index) for index in indices)
            right = tuple(point(landmarks, index + 1) for index in indices)
            if min(item[3] for item in (*left, *right)) >= 0.6:
                symmetry = abs(angle(*left) - angle(*right))
        entered = ((direction == "DECREASE_INCREASE" and current_angle < enter_threshold)
                   or (direction == "INCREASE_DECREASE" and current_angle > enter_threshold))
        if entered and current is None:
            current = {
                "minimum": current_angle, "maximum": current_angle, "frames": 1,
                "bodyAngle": body_angle, "leftRightAngleDiff": symmetry,
            }
        elif current is not None:
            current["frames"] += 1
            is_more_extreme = ((direction == "DECREASE_INCREASE" and current_angle < current["minimum"])
                               or (direction == "INCREASE_DECREASE" and current_angle > current["maximum"]))
            if is_more_extreme:
                current["bodyAngle"] = body_angle
            current["minimum"] = min(current["minimum"], current_angle)
            current["maximum"] = max(current["maximum"], current_angle)
            if symmetry is not None:
                previous = current["leftRightAngleDiff"]
                current["leftRightAngleDiff"] = symmetry if previous is None else max(previous, symmetry)
        completed = current is not None and (
            (direction == "DECREASE_INCREASE" and current_angle > exit_threshold)
            or (direction == "INCREASE_DECREASE" and current_angle < exit_threshold)
        )
        if completed and current["frames"] >= min_frames:
            minimum = current["minimum"]
            maximum = current["maximum"]
            extreme = minimum if direction == "DECREASE_INCREASE" else maximum
            values = {
                "minAngle": minimum,
                "maxAngle": maximum,
                "angleRange": maximum - minimum,
                "bodyAngle": current["bodyAngle"],
                "leftRightAngleDiff": current["leftRightAngleDiff"],
                "durationSeconds": current["frames"] / sample_rate,
            }
            reasons, deduction = apply_rules(values, rules)
            reps.append(Rep(reasons, extreme, values, deduction))
            extremes.append(extreme)
            current = None
        elif completed:
            current = None

    joint_label = params["joint"].title().replace("_", "")
    metrics = {
        f"minimum{joint_label}Angle": round(min(extremes), 1) if extremes else None,
        f"maximum{joint_label}Angle": round(max(extremes), 1) if extremes else None,
    }
    return result(config, reps, duration, len(frames), metrics)


def analyze_open_close_cycle(frames: list[Any], duration: float,
                             config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    reps: list[Rep] = []
    current: dict[str, Any] | None = None
    widths: list[float] = []
    for landmarks in frames:
        required = (11, 12, 15, 16, 23, 24, 27, 28)
        if sum(point(landmarks, index)[3] for index in required) / len(required) < 0.55:
            continue
        left_shoulder = point(landmarks, 11)
        right_shoulder = point(landmarks, 12)
        left_wrist = point(landmarks, 15)
        right_wrist = point(landmarks, 16)
        left_hip = point(landmarks, 23)
        right_hip = point(landmarks, 24)
        left_ankle = point(landmarks, 27)
        right_ankle = point(landmarks, 28)
        torso = distance(
            ((left_shoulder[0] + right_shoulder[0]) / 2, (left_shoulder[1] + right_shoulder[1]) / 2),
            ((left_hip[0] + right_hip[0]) / 2, (left_hip[1] + right_hip[1]) / 2),
        )
        if torso < 0.05:
            continue
        ankle_width = distance(left_ankle, right_ankle) / torso
        arms_open = (left_wrist[1] < left_shoulder[1] - params["wristAboveShoulderMargin"]
                     and right_wrist[1] < right_shoulder[1] - params["wristAboveShoulderMargin"])
        arms_closed = left_wrist[1] > left_shoulder[1] and right_wrist[1] > right_shoulder[1]
        is_open = arms_open and ankle_width > params["openThreshold"]
        is_closed = arms_closed and ankle_width < params["closeThreshold"]
        if is_open and current is None:
            current = {"minimum": ankle_width, "maximum": ankle_width, "frames": 1}
        elif current is not None:
            current["frames"] += 1
            current["minimum"] = min(current["minimum"], ankle_width)
            current["maximum"] = max(current["maximum"], ankle_width)
        if current is not None and is_closed:
            if current["frames"] >= params["minFrames"]:
                values = {
                    "maxValue": current["maximum"],
                    "minValue": current["minimum"],
                    "valueRange": current["maximum"] - current["minimum"],
                    "durationSeconds": current["frames"] / sample_rate,
                }
                reasons, deduction = apply_rules(values, config["rules"])
                reps.append(Rep(reasons, current["maximum"], values, deduction))
                widths.append(current["maximum"])
            current = None
    metrics = {"maximumAnkleTorsoRatio": round(max(widths), 2) if widths else None}
    return result(config, reps, duration, len(frames), metrics)


def body_line_angle(landmarks: Any) -> float | None:
    side = reliable_side(landmarks, (11, 23, 27))
    if side is None:
        return None
    return angle(*(point(landmarks, index) for index in side))


def make_rep(values: dict[str, float], rules: list[dict[str, Any]]) -> Rep:
    reasons, deduction = apply_rules(values, rules)
    metric = values.get("maxDisplacement", values.get("maxValue", values.get("angleRange", 0.0)))
    return Rep(reasons, metric, values, deduction)


def analyze_hold_duration(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    reps: list[Rep] = []
    current: list[float] = []

    def finish() -> None:
        nonlocal current
        hold_seconds = len(current) / sample_rate
        if current and hold_seconds >= params["minHoldSeconds"]:
            values = {
                "minValue": min(current), "maxValue": max(current),
                "valueRange": max(current) - min(current), "durationSeconds": hold_seconds,
            }
            reps.append(make_rep(values, config["rules"]))
        current = []

    for landmarks in frames:
        value = body_line_angle(landmarks)
        if value is not None and params["targetMin"] <= value <= params["targetMax"]:
            current.append(value)
        else:
            finish()
    finish()
    total_hold = sum(rep.metrics["durationSeconds"] for rep in reps)
    return result(config, reps, duration, len(frames), {"totalHoldSeconds": round(total_hold, 2)})


def analyze_displacement_cycle(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    index = LANDMARKS[params["landmark"]]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    baseline: float | None = None
    current: dict[str, Any] | None = None
    reps: list[Rep] = []
    for landmarks in frames:
        values = []
        for side in (index, index + 1):
            item = point(landmarks, side)
            if item[3] >= 0.55:
                values.append(item[1])
        if not values:
            continue
        raw = sum(values) / len(values)
        if baseline is None:
            baseline = raw
        displacement = baseline - raw if params["direction"] == "UP_DOWN" else raw - baseline
        if current is None and displacement > params["enterDisplacement"]:
            current = {"minimum": raw, "maximum": raw, "maximumDisplacement": displacement, "frames": 1}
        elif current is not None:
            current["frames"] += 1
            current["minimum"] = min(current["minimum"], raw)
            current["maximum"] = max(current["maximum"], raw)
            current["maximumDisplacement"] = max(current["maximumDisplacement"], displacement)
        if current is not None and displacement < params["exitDisplacement"]:
            if current["frames"] >= params["minFrames"]:
                rep_values = {
                    "minValue": current["minimum"], "maxValue": current["maximum"],
                    "valueRange": current["maximum"] - current["minimum"],
                    "maxDisplacement": current["maximumDisplacement"],
                    "durationSeconds": current["frames"] / sample_rate,
                }
                reps.append(make_rep(rep_values, config["rules"]))
            current = None
    maximum = max((rep.metrics["maxDisplacement"] for rep in reps), default=None)
    return result(config, reps, duration, len(frames),
                  {"maximumDisplacement": round(maximum, 3) if maximum is not None else None})


def analyze_alternating_cycle(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    indices = JOINTS[params["joint"]]
    direction = params["direction"]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    trackers: list[dict[str, Any] | None] = [None, None]
    extremes: list[float | None] = [None, None]
    reps: list[Rep] = []
    last_side: int | None = None
    counts = [0, 0]
    for landmarks in frames:
        for side in (0, 1):
            points = tuple(point(landmarks, index + side) for index in indices)
            if min(item[3] for item in points) < 0.6:
                continue
            value = angle(*points)
            current = trackers[side]
            entered = ((direction == "DECREASE_INCREASE" and value < params["enterThreshold"])
                       or (direction == "INCREASE_DECREASE" and value > params["enterThreshold"]))
            if current is None and entered:
                current = {"minimum": value, "maximum": value, "frames": 1}
                trackers[side] = current
            elif current is not None:
                current["frames"] += 1
                current["minimum"] = min(current["minimum"], value)
                current["maximum"] = max(current["maximum"], value)
            completed = current is not None and (
                (direction == "DECREASE_INCREASE" and value > params["exitThreshold"])
                or (direction == "INCREASE_DECREASE" and value < params["exitThreshold"])
            )
            if completed:
                if current["frames"] >= params["minFrames"]:
                    extreme = current["minimum"] if direction == "DECREASE_INCREASE" else current["maximum"]
                    other = extremes[1 - side]
                    values = {
                        "minAngle": current["minimum"], "maxAngle": current["maximum"],
                        "angleRange": current["maximum"] - current["minimum"],
                        "bodyAngle": None,
                        "leftRightAngleDiff": abs(extreme - other) if other is not None else None,
                        "durationSeconds": current["frames"] / sample_rate,
                        "sequenceError": float(last_side == side),
                    }
                    reps.append(make_rep(values, config["rules"]))
                    extremes[side] = extreme
                    last_side = side
                    counts[side] += 1
                trackers[side] = None
    return result(config, reps, duration, len(frames), {"leftCount": counts[0], "rightCount": counts[1]})


def rotation_value(landmarks: Any) -> float | None:
    required = (11, 12, 23, 24)
    if min(point(landmarks, index)[3] for index in required) < 0.55:
        return None
    left_shoulder = point(landmarks, 11)
    right_shoulder = point(landmarks, 12)
    left_hip = point(landmarks, 23)
    right_hip = point(landmarks, 24)
    torso = distance(
        ((left_shoulder[0] + right_shoulder[0]) / 2, (left_shoulder[1] + right_shoulder[1]) / 2),
        ((left_hip[0] + right_hip[0]) / 2, (left_hip[1] + right_hip[1]) / 2),
    )
    if torso < 0.05:
        return None
    return (left_shoulder[2] - right_shoulder[2]) / torso


def analyze_rotation_cycle(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    current: dict[str, Any] | None = None
    reps: list[Rep] = []
    last_sign = 0
    counts = {"left": 0, "right": 0}
    for landmarks in frames:
        value = rotation_value(landmarks)
        if value is None:
            continue
        sign = 1 if value > params["enterThreshold"] else -1 if value < -params["enterThreshold"] else 0
        if current is None and sign:
            current = {"sign": sign, "minimum": value, "maximum": value, "frames": 1}
        elif current is not None:
            current["frames"] += 1
            current["minimum"] = min(current["minimum"], value)
            current["maximum"] = max(current["maximum"], value)
        if current is not None and abs(value) < params["exitThreshold"]:
            if current["frames"] >= params["minFrames"]:
                values = {
                    "minValue": current["minimum"], "maxValue": current["maximum"],
                    "valueRange": current["maximum"] - current["minimum"],
                    "durationSeconds": current["frames"] / sample_rate,
                    "sequenceError": float(last_sign == current["sign"]),
                }
                reps.append(make_rep(values, config["rules"]))
                counts["left" if current["sign"] < 0 else "right"] += 1
                last_sign = current["sign"]
            current = None
    return result(config, reps, duration, len(frames), counts)


def analyze_step_cycle(frames: list[Any], duration: float, config: dict[str, Any]) -> dict[str, Any]:
    params = config["params"]
    sample_rate = len(frames) / duration if duration > 0 else 10.0
    interval_frames = round(params["minIntervalSeconds"] * sample_rate)
    baselines: list[float | None] = [None, None]
    trackers: list[dict[str, Any] | None] = [None, None]
    last_completions = [-10_000, -10_000]
    reps: list[Rep] = []
    last_side: int | None = None
    counts = [0, 0]
    for frame_index, landmarks in enumerate(frames):
        lifts: list[float | None] = []
        for side, index in enumerate((27, 28)):
            item = point(landmarks, index)
            if item[3] < 0.55:
                lifts.append(None)
                continue
            if baselines[side] is None:
                baselines[side] = item[1]
            lifts.append(baselines[side] - item[1])
        selected = [0, 1] if params["mode"] == "ALTERNATING" else [0]
        for side in selected:
            if params["mode"] == "SIMULTANEOUS":
                if any(value is None for value in lifts):
                    continue
                lift = (lifts[0] + lifts[1]) / 2
            else:
                lift = lifts[side]
                if lift is None:
                    continue
            current = trackers[side]
            if current is None and lift > params["enterHeight"] and frame_index - last_completions[side] >= interval_frames:
                current = {"minimum": lift, "maximum": lift, "frames": 1}
                trackers[side] = current
            elif current is not None:
                current["frames"] += 1
                current["minimum"] = min(current["minimum"], lift)
                current["maximum"] = max(current["maximum"], lift)
            if current is not None and lift < params["exitHeight"]:
                if current["frames"] >= params["minFrames"]:
                    values = {
                        "minValue": current["minimum"], "maxValue": current["maximum"],
                        "valueRange": current["maximum"] - current["minimum"],
                        "maxDisplacement": current["maximum"],
                        "durationSeconds": current["frames"] / sample_rate,
                        "sequenceError": float(params["mode"] == "ALTERNATING" and last_side == side),
                    }
                    reps.append(make_rep(values, config["rules"]))
                    counts[side] += 1
                    if params["mode"] == "ALTERNATING":
                        last_side = side
                    last_completions[side] = frame_index
                trackers[side] = None
    metrics = ({"leftCount": counts[0], "rightCount": counts[1]} if params["mode"] == "ALTERNATING"
               else {"jumpCount": counts[0]})
    return result(config, reps, duration, len(frames), metrics)


def read_pose_frames(video_path: str) -> tuple[list[Any], float]:
    capture = cv2.VideoCapture(video_path)
    if not capture.isOpened():
        raise ValueError("无法读取视频，请使用 MP4、MOV 或 WebM 格式")
    fps = float(capture.get(cv2.CAP_PROP_FPS))
    frame_count = int(capture.get(cv2.CAP_PROP_FRAME_COUNT))
    if not math.isfinite(fps) or fps <= 0:
        fps = 25.0
    duration = frame_count / fps if frame_count > 0 else 0.0
    if duration > 10.2:
        capture.release()
        raise ValueError("视频不能超过 10 秒")
    options = vision.PoseLandmarkerOptions(
        base_options=mp_python.BaseOptions(model_asset_path=MODEL_PATH),
        running_mode=vision.RunningMode.VIDEO,
        num_poses=1,
        min_pose_detection_confidence=0.5,
        min_pose_presence_confidence=0.5,
        min_tracking_confidence=0.5,
    )
    frames: list[Any] = []
    sample_step = max(1, round(fps / 10))
    frame_index = 0
    try:
        with vision.PoseLandmarker.create_from_options(options) as landmarker:
            while True:
                ok, frame = capture.read()
                if not ok:
                    break
                current_index = frame_index
                frame_index += 1
                if current_index % sample_step != 0:
                    continue
                if max(frame.shape[0], frame.shape[1]) > 960:
                    scale = 960 / max(frame.shape[0], frame.shape[1])
                    frame = cv2.resize(frame, (round(frame.shape[1] * scale), round(frame.shape[0] * scale)))
                rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
                image = mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb)
                timestamp_ms = round(current_index / fps * 1000)
                detected = landmarker.detect_for_video(image, timestamp_ms)
                if detected.pose_landmarks:
                    frames.append(detected.pose_landmarks[0])
    finally:
        capture.release()
    if duration <= 0:
        duration = frame_index / fps
    if not frames:
        raise ValueError("未检测到完整人体，请确保单人全身入镜并保持光线充足")
    return frames, duration


def analyze_video(video_path: str, exercise: str, config: dict[str, Any]) -> dict[str, Any]:
    validated = validate_config(config, exercise)
    frames, duration = read_pose_frames(video_path)
    algorithm = validated["algorithm"]
    if algorithm == "JOINT_ANGLE_CYCLE":
        return analyze_joint_cycle(frames, duration, validated)
    if algorithm == "OPEN_CLOSE_CYCLE":
        return analyze_open_close_cycle(frames, duration, validated)
    if algorithm == "HOLD_DURATION":
        return analyze_hold_duration(frames, duration, validated)
    if algorithm == "ROTATION_CYCLE":
        return analyze_rotation_cycle(frames, duration, validated)
    if algorithm == "ALTERNATING_CYCLE":
        return analyze_alternating_cycle(frames, duration, validated)
    if algorithm == "STEP_CYCLE":
        return analyze_step_cycle(frames, duration, validated)
    return analyze_displacement_cycle(frames, duration, validated)
