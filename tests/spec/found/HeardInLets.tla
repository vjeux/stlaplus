---- MODULE HeardInLets ----
EXTENDS Integers, TLC
CONSTANT K
Says(k) == IF PrintT(<<"instance", k>>) THEN k + K ELSE 0
Still(k) == k + K
====
