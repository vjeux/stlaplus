---- MODULE PrintAsMadeInDomain ----
\* As PrintAsMade: the set stands in the domain of a function.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, t, e, f, q
A0 == /\ n < 4
      /\ n' = n + 1
      /\ s' = ({z3 \in {q[z5] : z5 \in DOMAIN q} : z3 \in (IF Cardinality(s) > 1 THEN {<<2, {2}>>} ELSE t)} \cup ({z18 : z18 \in {<<2, {2}>>}} \cap (DOMAIN [z23 \in {<<1, 1..1>>, <<0, {0}>>, <<2, {z29 \in 0..9 : z29 >= 2 /\ z29 <= 2}>>} |-> 1])))
      /\ t' = {z31 : z31 \in s}
      /\ e' = (IF q = <<>> THEN e ELSE q[Len(q)])
      /\ f' = [z37 \in DOMAIN f \cup {e} |-> e]
      /\ q' = SelectSeq(q, LAMBDA z100 : z100 \in {<<2, ({2} \cup (2..2))>>, <<2, 2..2>>})
A1 == /\ n < 4
      /\ n' = n + 1
      /\ s' = s
      /\ t' = (s \cup t)
      /\ e' = <<2, 2..2>>
      /\ f' = (IF e \in DOMAIN f THEN [f EXCEPT ![e] = @] ELSE f)
      /\ q' = (IF Len(q) < 3 THEN Append(q, (CHOOSE z141 \in {<<0, {0}>>, <<1, {z145 \in 0..9 : z145 >= 1 /\ z145 <= 1}>>, <<1, 1..1>>} \cup {e} : z141 = e)) ELSE Tail(q))
A2 == /\ n < 4
      /\ n' = n + 1
      /\ s' = (IF Cardinality({z153 \in s : z153 \in s}) > 1 THEN {f[z159] : z159 \in DOMAIN f} ELSE (s \cap {<<0, {0}>>, <<1, {z168 \in 0..9 : z168 >= 1 /\ z168 <= 1}>>, <<0, {z169 \in 0..9 : z169 >= 0 /\ z169 <= 0}>>}))
      /\ t' = ((UNION {{<<1, 1..1>>, <<2, ({2} \cup (2..2))>>, <<1, 1..1>>} \cup {z173} : z173 \in t}) \cup (UNION {{<<2, 2..2>>} \cup {z182} : z182 \in t}))
      /\ e' = <<2, {2}>>
      /\ f' = ((<<1, 1..1>> :> e) @@ f)
      /\ q' = <<(IF q = <<>> THEN e ELSE q[Len(q)])>> \o SubSeq(q, 1, Len(q) - 1)
A3 == /\ n < 4
      /\ n' = n + 1
      /\ s' = {<<1, ({1} \cup (1..1))>>, <<0, {0, 0}>>, <<0, {z234 \in 0..9 : z234 >= 0 /\ z234 <= 0}>>}
      /\ t' = ((DOMAIN [z238 \in {<<2, 2..2>>, e, e} |-> 1]) \cup {<<1, {z248 \in 0..9 : z248 >= 1 /\ z248 <= 1}>>, <<2, 2..2>>, <<1, 1..1>>, <<2, {2}>>, <<2, ({2} \cup (2..2))>>})
      /\ e' = (CHOOSE z254 \in t \cup {e} : z254 = e)
      /\ f' = [z257 \in DOMAIN f \cup {e} |-> e]
      /\ q' = <<(IF e \in (UNION SUBSET {<<2, {z293 \in 0..9 : z293 >= 2 /\ z293 <= 2}>>, <<2, {z294 \in 0..9 : z294 >= 2 /\ z294 <= 2}>>, <<1, {1, 1}>>, <<1, {z296 \in 0..9 : z296 >= 1 /\ z296 <= 1}>>}) THEN e ELSE <<0, {0}>>)>> \o SubSeq(q, 1, Len(q) - 1)
Init == /\ n = 0 /\ s = {<<2, {2}>>, <<2, {z306 \in 0..9 : z306 >= 2 /\ z306 <= 2}>>, <<2, {z307 \in 0..9 : z307 >= 2 /\ z307 <= 2}>>, <<2, {2}>>, <<1, 1..1>>} /\ t = {<<1, 1..1>>, <<2, ({2} \cup (2..2))>>}
        /\ e \in {<<2, 2..2>>, <<0, {0}>>, <<1, {1}>>, <<2, {2}>>, <<2, {z316 \in 0..9 : z316 >= 2 /\ z316 <= 2}>>}
        /\ f = [y \in s |-> y]
        /\ q = <<>>
Next == A0 \/ A1 \/ A2 \/ A3
Inv == n # 4 \/ PrintT(<<n, s, t, e, f, q>>)
Inv2 == n < 3 \/ e \in s \cup t
MvX == (n = n) ~> Inv
====
