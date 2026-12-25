---- MODULE UnionOrder ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, t, e, q
A0 == /\ n < 4
      /\ n' = n + 1
      /\ s' = {[y \in {1} |-> {2}], [y \in {1} |-> 0..0], [y \in {1} |-> {2}], (1 :> {})}
      /\ t' = t
      /\ e' \in (UNION {s, {(IF q = <<>> THEN e ELSE q[Len(q)]), [y \in {1} |-> 1..1], e}})
      /\ q' = SelectSeq(q, LAMBDA z31 : z31 \in t)
A1 == /\ n < 4
      /\ n' = n + 1
      /\ s' = {(1 :> {0}), (1 :> {2}), (1 :> 1..1), <<{2}>>, (1 :> 2..2)}
      /\ t' = {(1 :> {1}), <<2..2>>}
      /\ e' = e
      /\ q' = Append(q, (1 :> ({2} \cup (2..2))))
A2 == /\ n < 4
      /\ n' = n + 1
      /\ s' = (DOMAIN [z63 \in s |-> 1])
      /\ t' = t
      /\ e' = <<1..1>>
      /\ q' = <<e>>
Init == /\ n = 0 /\ s = {[y \in {1} |-> {}], [y \in {1} |-> ({0} \cup (0..0))], <<0..0>>, [y \in {1} |-> ({0} \cup (0..0))], (1 :> ({2} \cup (2..2)))} /\ t = {(1 :> ({0} \cup (0..0))), (1 :> 1..1), (1 :> 2..2), <<{}>>}
        /\ e \in {(1 :> {}), (1 :> 0..0), <<2..2>>, (1 :> {2}), (1 :> ({0} \cup (0..0)))}
        /\ q = <<>>
Next == A0 \/ A1 \/ A2
Inv == n # 4 \/ PrintT(<<n, s, t, e, q>>)
Inv2 == TRUE
====
