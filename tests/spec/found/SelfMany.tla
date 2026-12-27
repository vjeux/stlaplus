---- MODULE SelfMany ----
(* Where functions for operators that use themselves end, as in blood-tla: such a function gets at most 8 names and 128 words for them, and gives at most 128 words. Beyond that, TLC's evaluator works the value out.
   The arguments of Eight move by one place in each call, and so do their ranges in each round. After three rounds some still grow, so these have no upper end. *)
EXTENDS Integers, Sequences
VARIABLES n, m, a, b, c, d, e
\* function Eight: v 0.., u 0.., t 0.., s 0.., r 0.., q 0.., p 0.., i ..8 gives 0..
\* no function Nine: a function: too many names
\* no function More: a function: too many words
\* function Gives: k 0.., i ..3 gives (128 x 0..4)
\* no function GivesMore: a function: too many words
RECURSIVE Eight(_, _, _, _, _, _, _, _), Nine(_, _, _, _, _, _, _, _, _), Words(_, _), More(_, _), Gives(_, _), GivesMore(_, _)
Eight(i, p, q, r, s, t, u, v) == IF i = 0 THEN p + 2 * q + 3 * r + 4 * s + 5 * t + 6 * u + 7 * v ELSE Eight(i - 1, v, p, q, r, s, t, u)
Nine(i, p, q, r, s, t, u, v, w) == IF i = 0 THEN p + 2 * q + 3 * r + 4 * s + 5 * t + 6 * u + 7 * v + 8 * w ELSE Nine(i - 1, w, p, q, r, s, t, u, v)
Words(i, f) == IF i = 0 THEN f[1] + f[127] ELSE Words(i - 1, [f EXCEPT ![i] = @ + f[128 - i], ![127] = @ + 1])
More(i, f) == IF i = 0 THEN f[1] + f[128] ELSE More(i - 1, [f EXCEPT ![i] = @ + f[129 - i], ![128] = @ + 1])
Gives(i, k) == IF i <= 0 THEN [j \in 1..128 |-> (j * k) % 5] ELSE Gives(i - 1, k + 1)
GivesMore(i, k) == IF i <= 0 THEN [j \in 1..129 |-> (j * k) % 5] ELSE GivesMore(i - 1, k + 1)
Init == n = 0 /\ m = 1 /\ a = 0 /\ b = 0 /\ c = 0 /\ d = [j \in 1..128 |-> 0] /\ e = [j \in 1..129 |-> 0]
Next == /\ n < 40 /\ n' = n + 1 /\ m' = (m * 7 + 1) % 1000
        /\ a' = Eight(n % 9, n, 1, a % 7, 3, n % 4, 5, 6) /\ b' = Nine(n % 10, n, 1, b % 7, 3, n % 4, 5, 6, 7)
        /\ c' = Words(n % 6, [j \in 1..127 |-> (j + n) % 3]) + More(n % 6, [j \in 1..128 |-> (j + n) % 3])
        /\ d' = Gives(m % 4, m) /\ e' = GivesMore(m % 4, m)
====
