#!/usr/bin/env bash
# Prints what a hung unit test JVM is doing, then stops it so Gradle fails at once.
#
# The whole suite takes about 1 minute. Some CI runs stop inside
# :app:testDebugUnitTest with no output until the job timeout. Start this next to
# Gradle: `bash scripts/ci-test-watchdog.sh 300 &`. The argument is how many
# seconds one test JVM may live.
limit="${1:-300}"
while sleep 15; do
  for pid in $(jcmd -l 2>/dev/null | awk '/Gradle Test Executor/ {print $1}'); do
    age="$(ps -o etimes= -p "$pid" | tr -d ' ')"
    if [ -z "$age" ] || [ "$age" -lt "$limit" ]; then continue; fi
    echo "::error::Unit test JVM $pid hung: alive for ${age}s, limit ${limit}s. Its threads and memory follow."
    timeout 30 jcmd "$pid" VM.flags
    timeout 30 jcmd "$pid" GC.heap_info
    timeout 15 jstat -gcutil "$pid" 1000 5
    # Two dumps: a stack that is the same in both is stuck, one that moves is a loop.
    timeout 30 jcmd "$pid" Thread.print -l
    sleep 10
    timeout 30 jcmd "$pid" Thread.print -l
    kill -9 "$pid"
  done
done
