---- MODULE Inst ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLE u
G(p) == (u + k + p) % 5
H == (u * k) % 5
Lv == (u + TLCGet("level")) % 5
RECURSIVE R(_)
R(p) == IF p <= 0 THEN u ELSE (R(p - 1) + k) % 5
Fx[p \in 0..4] == IF p = 0 THEN u ELSE (Fx[p - 1] + k) % 5
Se == {p \in 0..4 : p < u \/ p = k}
Nx == [p \in 0..2 |-> [r \in 0..2 |-> (u + k + p + r) % 5]]
Up(F(_)) == (F(u) + F(k)) % 5
Ev == \E p \in 0..k : p = u
Pr == (u' + u + k) % 5
====
