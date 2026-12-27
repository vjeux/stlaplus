---- MODULE PrintAsMadeInTuple ----
\* As PrintAsMade: the set stands in a tuple.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, t, e, f, q
A0 == /\ n < 5
      /\ n' = n + 1
      /\ (n < 2 \/ e \in (IF Cardinality({(0..0)}) > 1 THEN s ELSE s))
      /\ s' = ((IF Cardinality({e, ({3}), (3..3)}) > 1 THEN (UNION {{({0}), ({0, 0}), ({1}), ({z29 \in 0..9 : z29 >= 2 /\ z29 <= 2}), ({0})}, {({3}), (({3} \cup (3..3))), ({0, 0}), ({z36 \in 0..9 : z36 >= 1 /\ z36 <= 1})}}) ELSE {z37[1] : z37 \in (t \X {1})}) \cup {(IF e \in {({0}), (({2} \cup (2..2)))} THEN e ELSE (3..3)), e, e})
      /\ t' = {z52 \in t : z52 \in s}
      /\ e' = (CHOOSE z59 \in s \cup {({2})} : TRUE)
      /\ f' = [z63 \in (DOMAIN [z64 \in t |-> 1]) |-> z63]
      /\ q' = q
A1 == /\ n < 5
      /\ n' = n + 1
      /\ s' \in {({z86 : z86 \in (UNION {{z88} : z88 \in t})} \cup (({(2..2), ({0})} \cup {({z102 \in 0..9 : z102 >= 3 /\ z102 <= 3}), ({z103 \in 0..9 : z103 >= 1 /\ z103 <= 1}), ({1}), ({z105 \in 0..9 : z105 >= 0 /\ z105 <= 0})}) \cup (UNION {{(2..2), ({0}), ({z112 \in 0..9 : z112 >= 2 /\ z112 <= 2}), ({1}), (({1} \cup (1..1)))}, t}))), (UNION SUBSET {(1..1), ({1})})}
      /\ t' = (UNION {{(2..2), (0..0)}, (UNION {{IF z132 = 1 THEN (3..3) ELSE e : z132 \in {1, 2, 3}}, {({0}), (1..1), ({2}), (1..1)}, ({({z147 \in 0..9 : z147 >= 2 /\ z147 <= 2}), (0..0), (0..0), ({0})} \ {({1})})})})
      /\ e' = e
      /\ f' = (IF e \in DOMAIN f THEN [f EXCEPT ![e] = @] ELSE f)
      /\ q' = (IF Len(q) < 3 THEN Append(q, ({1})) ELSE Tail(q))
Init == /\ n = 0 /\ s = {(3..3), (3..3)} /\ t = {(1..1)}
        /\ e \in {(1..1), ({2}), ({z200 \in 0..9 : z200 >= 3 /\ z200 <= 3}), ({1}), (({2} \cup (2..2)))}
        /\ f = [y \in s |-> y]
        /\ q = <<e>>
Next == A0 \/ A1
Inv == n # 5 \/ PrintT(<<n, s, t, e, f, q>>)
Inv2 == n < 4 \/ e \in s \cup t
MvX == (n = n) ~> (Inv \/ TRUE)
====
