---- MODULE ListedLeft ----
(* Equal members that are written in two ways: TLC takes those of the left set if it is listed, else those of the right one. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, m, s, t, e, f
Init == n = 0 /\ m = 0 /\ s = {<<0..1>>, <<3..3>>, <<1..1>>} /\ t = {<<2..2>>, <<3..3>>} /\ e = <<{3}>> /\ f = (<<{0, 1}>> :> 1 @@ <<{1}>> :> 2)
A == t' \in {s \cup {<<0..0>>}, {<<{2}>>}} /\ UNCHANGED <<s, e, f>>
B == e' \in ((UNION {t \cup {z} : z \in ({<<3..3>>, <<2..2>>} \cap t)}) \cap DOMAIN f) \cup {<<{3}>>} /\ UNCHANGED <<s, f>> /\ t' = {<<2..2>>, <<3..3>>}
C == e' \in ((UNION {{<<x>>, <<0..1>>} : x \in SUBSET {n % 3}}) \cap DOMAIN f) \cup {<<{3}>>} /\ UNCHANGED <<s, f>> /\ t' = {<<2..2>>, <<3..3>>}
Next == n < 20 /\ n' = n + 1 /\ m' \in 0..3 /\ (A \/ B \/ C)
Inv == PrintT(<<n, t, e>>)
====
