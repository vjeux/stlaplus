---- MODULE PrintAsMadeInSet ----
\* As PrintAsMade: functions on 1..n and tuples in a set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, t, e
A0 == /\ n < 3
      /\ n' = n + 1
      /\ s' = {z1[1] : z1 \in ({(1 :> 2..2), <<{0, 0}>>, <<{1, 1}>>, (1 :> {1})} \X {1})}
      /\ t' = t
      /\ e' = e
A1 == /\ n < 3
      /\ n' = n + 1
      /\ s' = s
      /\ t' = (UNION {{IF z20 = 1 THEN [y \in {1} |-> {0}] ELSE [y \in {1} |-> 3..3] : z20 \in {1, 2, 3}}, (UNION {t \cup {z26} : z26 \in t}), {z32 : z32 \in s}})
      /\ e' = e
A2 == /\ n < 3
      /\ n' = n + 1
      /\ s' = {(1 :> 1..1), (1 :> 1..1)}
      /\ t' = (DOMAIN [z43 \in {(1 :> {1}), <<1..1>>} |-> 1])
      /\ e' = e
A3 == /\ n < 3
      /\ n' = n + 1
      /\ (n < 2 \/ [y \in {1} |-> ({0} \cup (0..0))] \in s)
      /\ s' = (UNION {{[y \in {1} |-> {3}], [y \in {1} |-> {0}], <<({1} \cup (1..1))>>}, s})
      /\ t' = t
      /\ e' \in (UNION {(UNION SUBSET t), (s \cup t)}) \cup {[y \in {1} |-> 0..0]}
Init == /\ n = 0 /\ s = {(1 :> 1..1), (1 :> 2..2)} /\ t = {[y \in {1} |-> {2}], [y \in {1} |-> {z84 \in 0..9 : z84 >= 2 /\ z84 <= 2}], [y \in {1} |-> 1..1]}
        /\ e \in {<<1..1>>}
Next == A0 \/ A1 \/ A2 \/ A3
Inv == n # 3 \/ PrintT(<<n, s, t, e>>)
Inv2 == (s \cup t) = (t \ {[y \in {1} |-> {0}]}) \/ TRUE
MvX == (n = n) ~> (Inv \/ TRUE)
====
