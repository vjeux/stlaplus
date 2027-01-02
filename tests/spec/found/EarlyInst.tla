---- MODULE EarlyInst ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
Text == ToString(K)
D(k) == Text \o ToString({i \in 1..5 : i # k})
====
