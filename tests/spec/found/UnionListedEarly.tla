---- MODULE UnionListedEarly ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
S == [1..1 -> {5}] \cup [1..1 -> {1}]
Init == n = 0 /\ x = <<1>>
Next == n < 60 /\ n' = n + 1 /\ x' \in S /\ (n # 40 \/ S # {}) /\ (n % 10 # 1 \/ PrintT(<<n, x'>>))
====
