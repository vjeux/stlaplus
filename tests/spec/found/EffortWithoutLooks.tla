---- MODULE EffortWithoutLooks ----
\* The first member decides both quantifiers over six names, but there are a million bindings behind it, for each one of the names around them. Nobody looks at an expression for them, so for a long time nothing said that this was too much, and the code of the invariant never came to an end.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES v, s, f
Init == v = 0 /\ s = {1, 3} /\ f = <<2, 0, 1>>
Next == v < 8 /\ v' = v + 1 /\ s' = s \cup {v % 7, 5} /\ f' = [i \in 1..3 |-> (i + v) % 4]
Inv == (\A a \in 0..(27 + (v % 38)), b \in 1..2, c \in 0..(3 + (v % 6)) : (\E d, e \in [1..2 -> 0..1], g, h \in SUBSET s, i, j \in 0..(1 + (v % 3)) : (j * f[1 + (i % 3)] # 38 + v \/ 12 \div (f[1 + (i % 3)] - 8) # 99))) \/ v < 8
====
