---- MODULE ListsThatStandThere ----
\* Lists, sets and records with numbers and strings that stand there, beside names, constants and what has to be worked out: each value belongs to one evaluation only, also if a list is changed or sorted afterwards, and TLC counts no number and no string.
EXTENDS Integers, Sequences, TLC
CONSTANTS K, M
VARIABLES n, out
L(x) == <<1, x, "a", K, <<2, x>>, 3>>
S(x) == {3, x, 1, K, 2}
R(x) == [b |-> 1, a |-> x, d |-> M, c |-> "s"]
All(x) == <<4, 5, "b", {2, 1}, <<>>>>
T(x) == LET l == L(x) IN <<l, [l EXCEPT ![1] = x], l, Append(l, 1), [l EXCEPT ![2] = @ + 1, ![6] = 0], l>>
U(x) == LET r == R(x) IN <<r, [r EXCEPT !.b = x], r, DOMAIN r, [r EXCEPT !.a = 0], r = R(x), r>>
V(x) == LET s == S(x) IN <<ToString(s), s, ToString(s), x \in s, s \cup {x + 7}, ToString(S(x))>>
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<T(n), U(n), V(n), All(n), L(n) = L(n + 1), L(n) = L(n), {L(n), L(1)}>>
====
