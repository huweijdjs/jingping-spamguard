#!/usr/bin/env bash
# 一键跑全部电脑端检查：单测 / 审查基准 / 沙盘回放 / v1.8 新功能单测。只依赖 JDK，不需要 Android SDK。
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
JDK="${JAVA_HOME:-/home/user/jdk17}"
JAVAC="$JDK/bin/javac"
JAVA="$JDK/bin/java"
OUT="$PROJ/build/check"
SRC="$PROJ/src/com/jingping/spamguard/Classifier.java $PROJ/src/com/jingping/spamguard/Defaults.java $PROJ/src/com/jingping/spamguard/RuleMerge.java $PROJ/src/com/jingping/spamguard/Throttle.java"

rm -rf "$OUT"
mkdir -p "$OUT"

echo "== 1/5 单测 TestClassifier =="
"$JAVAC" -encoding UTF-8 -d "$OUT" $SRC "$PROJ/tools/TestClassifier.java"
"$JAVA" -cp "$OUT" TestClassifier | tail -2

echo "== 2/5 规则导入合并单测 TestRuleMerge =="
"$JAVAC" -encoding UTF-8 -d "$OUT" $PROJ/src/com/jingping/spamguard/RuleMerge.java "$PROJ/tools/TestRuleMerge.java"
"$JAVA" -cp "$OUT" TestRuleMerge | tail -1

echo "== 3/5 审查基准 AuditRun（正常通知误封 / 垃圾通知漏拦）=="
"$JAVAC" -encoding UTF-8 -d "$OUT" $SRC "$PROJ/tools/AuditRun.java"
"$JAVA" -cp "$OUT" com.jingping.spamguard.AuditRun | grep -E "正常通知|垃圾通知|\[误封\]|\[漏拦\]|SUMMARY"

echo "== 4/5 沙盘回放 SimRun =="
"$JAVAC" -encoding UTF-8 -d "$OUT" $SRC "$PROJ/tools/SimRun.java"
"$JAVA" -cp "$OUT" com.jingping.spamguard.SimRun | tail -1

echo "== 5/5 v1.8 新功能单测 TestFeatures（免打扰时段 / 按 App 覆盖 / 节流 / 规则整理）=="
"$JAVAC" -encoding UTF-8 -d "$OUT" $SRC "$PROJ/tools/TestFeatures.java"
"$JAVA" -cp "$OUT" TestFeatures | tail -1

echo "== check.sh 全部完成 =="
