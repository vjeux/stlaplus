-------------------------------- MODULE Line --------------------------------
(***************************************************************************)
(* How several workers search in the order of one, see `Crew.line` in      *)
(* `spec/stla/spec/Crew.java`.  Worker 1 is the thread that has the store. *)
(* The others make the lists of next states, some states at a time, and    *)
(* worker 1 takes these lists in the order of the states.  It makes lists  *)
(* itself while the next one is not there.                                 *)
(*                                                                         *)
(* Two things are done without the monitor, so that nobody waits for       *)
(* nothing: worker 1 looks whether the next list is there, and it keeps    *)
(* for itself for a while what it has done.  It waits for a list at a      *)
(* place of its own, the gate.  Each `wait` goes on only after somebody    *)
(* has woken it, so a signal that is missing shows as a deadlock.          *)
(***************************************************************************)
EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS Worker,   \* 1 .. some number
          Graphs,   \* how many new states each state has, functions from 0 .. some number; the search begins with state 0
          Ring,     \* so many lists wait or are made at most
          Share,    \* so many states get their lists together at most
          Tell,     \* after so many lists worker 1 has to tell the others what it has done
          Asks,     \* so often does TLC have to look at a state in the middle of a phase
          Stops,    \* so often does somebody want the workers to stop
          Fails     \* so often does a worker fail

Min(a, b) == IF a < b THEN a ELSE b
None == 1000
RECURSIVE Sum(_, _, _)
Sum(f, a, b) == IF a >= b THEN 0 ELSE f[a] + Sum(f, a + 1, b)

(* --algorithm Line {
variables
  more \in Graphs,
  \* The lists: number k stands at the place k % Ring. The states of each one, and its number and one more as soon as it is there.
  from = [i \in 0 .. Ring - 1 |-> 0], to = [i \in 0 .. Ring - 1 |-> 0], there = [i \in 0 .. Ring - 1 |-> 0],
  \* So many lists were begun; the first state without one. And what the others know: so many lists were taken, and the end of the states.
  begun = 0, next = 0, taken = 0, ready = 1,
  \* What only worker 1 knows: the same as it is now, the first state that is not done, and how many lists were begun when it was here the last time.
  taken1 = 0, top1 = 1, first1 = 0, seen1 = 0,
  \* A phase: whether there is one, and whether it ends; the workers in it, those that are not through with it, and those with nothing to do.
  busy = FALSE, ending = FALSE, joined = 0, active = 0, idle = 0,
  \* The threads that wait in the monitor, and the helpers that are called. Whether worker 1 waits for a list, whether it stands at the gate, and whether somebody has opened that.
  waiting = {}, called = {}, over = FALSE, waits = FALSE, gated = FALSE, came = FALSE,
  asks = 0, fails = 0, failed = FALSE;

define {
  Known(k) == ending = FALSE /\ next # ready /\ begun - taken # Ring
  Told == taken1 - taken < Tell /\ ~(idle > 0 /\ seen1 - taken1 <= Ring \div 2)
}

\* The monitor's `notify`, so many times.
macro notify(times_) {
  with (s \in {x \in SUBSET waiting : Cardinality(x) = Min(times_, Cardinality(waiting))}) { waiting := waiting \ s; };
}
\* The next list is there, or the phase is over.
macro comes() { if (waits) { waits := FALSE; came := TRUE; gated := FALSE; }; }
macro finish() { ending := TRUE; waiting := {}; comes(); }
\* Worker 1 tells the others what it has done, and wakes as many as there are lists to make.
macro tell() {
  if (idle > 0 /\ (top1 > ready \/ next < top1) /\ begun - taken1 <= Ring \div 2) { notify(Min(idle, (top1 - next + Share - 1) \div Share)); };
  taken := taken1; ready := top1; seen1 := begun;
}
\* The next states for a list of this worker, `end` is the end of those that somebody knows.
macro claim(end) {
  with (n \in 1 .. Min(Share, end - next)) { mine := begun; from[begun % Ring] := next; to[begun % Ring] := next + n; begun := begun + 1; next := next + n; };
}

process (w \in Worker)
variables mine = None;
{
Begin:
  if (self # 1) { goto Help; };
  \* ------------------------------------------------------------- the store
Phase:
  while (first1 < top1 /\ ~failed) {
    either {
      \* One state, by the store or by TLC.
      top1 := top1 + more[first1]; first1 := first1 + 1;
    }
    or {
      busy := TRUE; ending := FALSE; joined := 1; active := 1; idle := 0; waits := FALSE; begun := 0; taken := 0; taken1 := 0; seen1 := 0; next := first1; ready := top1; there := [i \in 0 .. Ring - 1 |-> 0];
      \* --------------------------------------------------------- it takes the lists
    Take:
      if (ending) { goto End; }
      else if (Told) { either { goto Look; } or { skip; }; };
    Tells:
      tell();
    Look:
      if (there[taken1 % Ring] = taken1 + 1) { goto Use; };
    Enter:
      if (first1 = top1) { taken := taken1; ready := top1; seen1 := begun; if (~ending) { finish(); }; goto End; }
      else {
        tell();
        if (there[taken1 % Ring] = taken1 + 1) { goto Use; }
        else {
          \* If enough waits, another worker comes. How much is enough makes no difference here.
          with (one \in IF joined < Cardinality(Worker) /\ idle = 0 /\ ~ending THEN BOOLEAN ELSE {FALSE}) {
            if (one) { joined := joined + 1; active := active + 1; called := called \cup {joined}; };
          };
          if (~ending /\ next # top1 /\ begun - taken1 # Ring) { claim(top1); goto Make; }
          else if (ending) { goto End; }
          else { waits := TRUE; came := FALSE; };
        };
      };
    Gate:
      if (~came) {
        gated := TRUE;
      Gated:
        await ~gated; goto Gate;
      }
      else { goto Take; };
    Make:
      either { skip; } or { await fails < Fails; fails := fails + 1; failed := TRUE; goto Failed; };
    Give:
      there[mine % Ring] := mine + 1; if (mine = taken) { comes(); }; mine := None; goto Take;
    Use:
      either { top1 := top1 + Sum(more, first1, to[taken1 % Ring]); first1 := to[taken1 % Ring]; taken1 := taken1 + 1; goto Take; }
      or {
        \* TLC has to look at one of these states: those before it are done, and the phase ends.
        await asks < Asks; asks := asks + 1;
        with (k \in first1 .. to[taken1 % Ring] - 1) { top1 := top1 + Sum(more, first1, k); first1 := k; };
      };
    Failed:
      if (~ending) { finish(); };
    End:
      taken := taken1; ready := top1; seen1 := begun; if (~ending) { finish(); }; active := active - 1;
    Last:
      if (active # 0) {
        waiting := waiting \cup {1};
      Woken:
        await 1 \notin waiting; goto Last;
      };
    Collect:
      \* All others are through with the phase.
      assert waiting = {} /\ active = 0 /\ called = {} /\ ~gated /\ (mine = None \/ ending); busy := FALSE; mine := None;
    };
  };
  assert failed \/ first1 = 1 + Sum(more, 0, first1); over := TRUE; goto Done;
  \* ------------------------------------------------------------- a helper waits for its call
Help:
  await self \in called \/ over;
  if (self \notin called) { goto Done; } else { called := called \ {self}; };
  \* ------------------------------------------------------------- the monitor: a list is there, and the next one begins
Visit:
  if (mine # None) { there[mine % Ring] := mine + 1; if (mine = taken) { comes(); }; };
  if (Known(0)) { claim(ready); }
  else if (ending) { mine := None; goto Leave; }
  else { mine := None; idle := idle + 1; waiting := waiting \cup {self}; goto Sleep; };
Work:
  either { goto Visit; } or { await fails < Fails; fails := fails + 1; failed := TRUE; mine := None; };
Fall:
  if (~ending) { finish(); }; goto Leave;
Sleep:
  await self \notin waiting; idle := idle - 1; goto Visit;
Leave:
  active := active - 1; if (active = 0) { waiting := {}; }; goto Help;
}

\* TLC's main thread, or a time limit.
process (main = 0)
variables stops = 0;
{
Main:
  while (stops < Stops) { stops := stops + 1; if (busy /\ ~ending) { finish(); }; };
}
} *)
\* BEGIN TRANSLATION (chksum(pcal) = "91bd44c4" /\ chksum(tla) = "8a1dd1e2")
VARIABLES pc, more, from, to, there, begun, next, taken, ready, taken1, top1, 
          first1, seen1, busy, ending, joined, active, idle, waiting, called, 
          over, waits, gated, came, asks, fails, failed

(* define statement *)
Known(k) == ending = FALSE /\ next # ready /\ begun - taken # Ring
Told == taken1 - taken < Tell /\ ~(idle > 0 /\ seen1 - taken1 <= Ring \div 2)

VARIABLES mine, stops

vars == << pc, more, from, to, there, begun, next, taken, ready, taken1, top1, 
           first1, seen1, busy, ending, joined, active, idle, waiting, called, 
           over, waits, gated, came, asks, fails, failed, mine, stops >>

ProcSet == (Worker) \cup {0}

Init == (* Global variables *)
        /\ more \in Graphs
        /\ from = [i \in 0 .. Ring - 1 |-> 0]
        /\ to = [i \in 0 .. Ring - 1 |-> 0]
        /\ there = [i \in 0 .. Ring - 1 |-> 0]
        /\ begun = 0
        /\ next = 0
        /\ taken = 0
        /\ ready = 1
        /\ taken1 = 0
        /\ top1 = 1
        /\ first1 = 0
        /\ seen1 = 0
        /\ busy = FALSE
        /\ ending = FALSE
        /\ joined = 0
        /\ active = 0
        /\ idle = 0
        /\ waiting = {}
        /\ called = {}
        /\ over = FALSE
        /\ waits = FALSE
        /\ gated = FALSE
        /\ came = FALSE
        /\ asks = 0
        /\ fails = 0
        /\ failed = FALSE
        (* Process w *)
        /\ mine = [self \in Worker |-> None]
        (* Process main *)
        /\ stops = 0
        /\ pc = [self \in ProcSet |-> CASE self \in Worker -> "Begin"
                                        [] self = 0 -> "Main"]

Begin(self) == /\ pc[self] = "Begin"
               /\ IF self # 1
                     THEN /\ pc' = [pc EXCEPT ![self] = "Help"]
                     ELSE /\ pc' = [pc EXCEPT ![self] = "Phase"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                               ready, taken1, top1, first1, seen1, busy, 
                               ending, joined, active, idle, waiting, called, 
                               over, waits, gated, came, asks, fails, failed, 
                               mine, stops >>

Phase(self) == /\ pc[self] = "Phase"
               /\ IF first1 < top1 /\ ~failed
                     THEN /\ \/ /\ top1' = top1 + more[first1]
                                /\ first1' = first1 + 1
                                /\ pc' = [pc EXCEPT ![self] = "Phase"]
                                /\ UNCHANGED <<there, begun, next, taken, ready, taken1, seen1, busy, ending, joined, active, idle, waits>>
                             \/ /\ busy' = TRUE
                                /\ ending' = FALSE
                                /\ joined' = 1
                                /\ active' = 1
                                /\ idle' = 0
                                /\ waits' = FALSE
                                /\ begun' = 0
                                /\ taken' = 0
                                /\ taken1' = 0
                                /\ seen1' = 0
                                /\ next' = first1
                                /\ ready' = top1
                                /\ there' = [i \in 0 .. Ring - 1 |-> 0]
                                /\ pc' = [pc EXCEPT ![self] = "Take"]
                                /\ UNCHANGED <<top1, first1>>
                          /\ over' = over
                     ELSE /\ Assert(failed \/ first1 = 1 + Sum(more, 0, first1), 
                                    "Failure of assertion at line 138, column 3.")
                          /\ over' = TRUE
                          /\ pc' = [pc EXCEPT ![self] = "Done"]
                          /\ UNCHANGED << there, begun, next, taken, ready, 
                                          taken1, top1, first1, seen1, busy, 
                                          ending, joined, active, idle, waits >>
               /\ UNCHANGED << more, from, to, waiting, called, gated, came, 
                               asks, fails, failed, mine, stops >>

Take(self) == /\ pc[self] = "Take"
              /\ IF ending
                    THEN /\ pc' = [pc EXCEPT ![self] = "End"]
                    ELSE /\ IF Told
                               THEN /\ \/ /\ pc' = [pc EXCEPT ![self] = "Look"]
                                       \/ /\ TRUE
                                          /\ pc' = [pc EXCEPT ![self] = "Tells"]
                               ELSE /\ pc' = [pc EXCEPT ![self] = "Tells"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              waits, gated, came, asks, fails, failed, mine, 
                              stops >>

Tells(self) == /\ pc[self] = "Tells"
               /\ IF idle > 0 /\ (top1 > ready \/ next < top1) /\ begun - taken1 <= Ring \div 2
                     THEN /\ \E s \in {x \in SUBSET waiting : Cardinality(x) = Min((Min(idle, (top1 - next + Share - 1) \div Share)), Cardinality(waiting))}:
                               waiting' = waiting \ s
                     ELSE /\ TRUE
                          /\ UNCHANGED waiting
               /\ taken' = taken1
               /\ ready' = top1
               /\ seen1' = begun
               /\ pc' = [pc EXCEPT ![self] = "Look"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken1, 
                               top1, first1, busy, ending, joined, active, 
                               idle, called, over, waits, gated, came, asks, 
                               fails, failed, mine, stops >>

Look(self) == /\ pc[self] = "Look"
              /\ IF there[taken1 % Ring] = taken1 + 1
                    THEN /\ pc' = [pc EXCEPT ![self] = "Use"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Enter"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              waits, gated, came, asks, fails, failed, mine, 
                              stops >>

Enter(self) == /\ pc[self] = "Enter"
               /\ IF first1 = top1
                     THEN /\ taken' = taken1
                          /\ ready' = top1
                          /\ seen1' = begun
                          /\ IF ~ending
                                THEN /\ ending' = TRUE
                                     /\ waiting' = {}
                                     /\ IF waits
                                           THEN /\ waits' = FALSE
                                                /\ came' = TRUE
                                                /\ gated' = FALSE
                                           ELSE /\ TRUE
                                                /\ UNCHANGED << waits, gated, 
                                                                came >>
                                ELSE /\ TRUE
                                     /\ UNCHANGED << ending, waiting, waits, 
                                                     gated, came >>
                          /\ pc' = [pc EXCEPT ![self] = "End"]
                          /\ UNCHANGED << from, to, begun, next, joined, 
                                          active, called, mine >>
                     ELSE /\ IF idle > 0 /\ (top1 > ready \/ next < top1) /\ begun - taken1 <= Ring \div 2
                                THEN /\ \E s \in {x \in SUBSET waiting : Cardinality(x) = Min((Min(idle, (top1 - next + Share - 1) \div Share)), Cardinality(waiting))}:
                                          waiting' = waiting \ s
                                ELSE /\ TRUE
                                     /\ UNCHANGED waiting
                          /\ taken' = taken1
                          /\ ready' = top1
                          /\ seen1' = begun
                          /\ IF there[taken1 % Ring] = taken1 + 1
                                THEN /\ pc' = [pc EXCEPT ![self] = "Use"]
                                     /\ UNCHANGED << from, to, begun, next, 
                                                     joined, active, called, 
                                                     waits, came, mine >>
                                ELSE /\ \E one \in IF joined < Cardinality(Worker) /\ idle = 0 /\ ~ending THEN BOOLEAN ELSE {FALSE}:
                                          IF one
                                             THEN /\ joined' = joined + 1
                                                  /\ active' = active + 1
                                                  /\ called' = (called \cup {joined'})
                                             ELSE /\ TRUE
                                                  /\ UNCHANGED << joined, 
                                                                  active, 
                                                                  called >>
                                     /\ IF ~ending /\ next # top1 /\ begun - taken1 # Ring
                                           THEN /\ \E n \in 1 .. Min(Share, top1 - next):
                                                     /\ mine' = [mine EXCEPT ![self] = begun]
                                                     /\ from' = [from EXCEPT ![begun % Ring] = next]
                                                     /\ to' = [to EXCEPT ![begun % Ring] = next + n]
                                                     /\ begun' = begun + 1
                                                     /\ next' = next + n
                                                /\ pc' = [pc EXCEPT ![self] = "Make"]
                                                /\ UNCHANGED << waits, came >>
                                           ELSE /\ IF ending
                                                      THEN /\ pc' = [pc EXCEPT ![self] = "End"]
                                                           /\ UNCHANGED << waits, 
                                                                           came >>
                                                      ELSE /\ waits' = TRUE
                                                           /\ came' = FALSE
                                                           /\ pc' = [pc EXCEPT ![self] = "Gate"]
                                                /\ UNCHANGED << from, to, 
                                                                begun, next, 
                                                                mine >>
                          /\ UNCHANGED << ending, gated >>
               /\ UNCHANGED << more, there, taken1, top1, first1, busy, idle, 
                               over, asks, fails, failed, stops >>

Gate(self) == /\ pc[self] = "Gate"
              /\ IF ~came
                    THEN /\ gated' = TRUE
                         /\ pc' = [pc EXCEPT ![self] = "Gated"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Take"]
                         /\ gated' = gated
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              waits, came, asks, fails, failed, mine, stops >>

Gated(self) == /\ pc[self] = "Gated"
               /\ ~gated
               /\ pc' = [pc EXCEPT ![self] = "Gate"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                               ready, taken1, top1, first1, seen1, busy, 
                               ending, joined, active, idle, waiting, called, 
                               over, waits, gated, came, asks, fails, failed, 
                               mine, stops >>

Make(self) == /\ pc[self] = "Make"
              /\ \/ /\ TRUE
                    /\ pc' = [pc EXCEPT ![self] = "Give"]
                    /\ UNCHANGED <<fails, failed>>
                 \/ /\ fails < Fails
                    /\ fails' = fails + 1
                    /\ failed' = TRUE
                    /\ pc' = [pc EXCEPT ![self] = "Failed"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              waits, gated, came, asks, mine, stops >>

Give(self) == /\ pc[self] = "Give"
              /\ there' = [there EXCEPT ![mine[self] % Ring] = mine[self] + 1]
              /\ IF mine[self] = taken
                    THEN /\ IF waits
                               THEN /\ waits' = FALSE
                                    /\ came' = TRUE
                                    /\ gated' = FALSE
                               ELSE /\ TRUE
                                    /\ UNCHANGED << waits, gated, came >>
                    ELSE /\ TRUE
                         /\ UNCHANGED << waits, gated, came >>
              /\ mine' = [mine EXCEPT ![self] = None]
              /\ pc' = [pc EXCEPT ![self] = "Take"]
              /\ UNCHANGED << more, from, to, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              asks, fails, failed, stops >>

Use(self) == /\ pc[self] = "Use"
             /\ \/ /\ top1' = top1 + Sum(more, first1, to[taken1 % Ring])
                   /\ first1' = to[taken1 % Ring]
                   /\ taken1' = taken1 + 1
                   /\ pc' = [pc EXCEPT ![self] = "Take"]
                   /\ asks' = asks
                \/ /\ asks < Asks
                   /\ asks' = asks + 1
                   /\ \E k \in first1 .. to[taken1 % Ring] - 1:
                        /\ top1' = top1 + Sum(more, first1, k)
                        /\ first1' = k
                   /\ pc' = [pc EXCEPT ![self] = "Failed"]
                   /\ UNCHANGED taken1
             /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                             seen1, busy, ending, joined, active, idle, 
                             waiting, called, over, waits, gated, came, fails, 
                             failed, mine, stops >>

Failed(self) == /\ pc[self] = "Failed"
                /\ IF ~ending
                      THEN /\ ending' = TRUE
                           /\ waiting' = {}
                           /\ IF waits
                                 THEN /\ waits' = FALSE
                                      /\ came' = TRUE
                                      /\ gated' = FALSE
                                 ELSE /\ TRUE
                                      /\ UNCHANGED << waits, gated, came >>
                      ELSE /\ TRUE
                           /\ UNCHANGED << ending, waiting, waits, gated, came >>
                /\ pc' = [pc EXCEPT ![self] = "End"]
                /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                                ready, taken1, top1, first1, seen1, busy, 
                                joined, active, idle, called, over, asks, 
                                fails, failed, mine, stops >>

End(self) == /\ pc[self] = "End"
             /\ taken' = taken1
             /\ ready' = top1
             /\ seen1' = begun
             /\ IF ~ending
                   THEN /\ ending' = TRUE
                        /\ waiting' = {}
                        /\ IF waits
                              THEN /\ waits' = FALSE
                                   /\ came' = TRUE
                                   /\ gated' = FALSE
                              ELSE /\ TRUE
                                   /\ UNCHANGED << waits, gated, came >>
                   ELSE /\ TRUE
                        /\ UNCHANGED << ending, waiting, waits, gated, came >>
             /\ active' = active - 1
             /\ pc' = [pc EXCEPT ![self] = "Last"]
             /\ UNCHANGED << more, from, to, there, begun, next, taken1, top1, 
                             first1, busy, joined, idle, called, over, asks, 
                             fails, failed, mine, stops >>

Last(self) == /\ pc[self] = "Last"
              /\ IF active # 0
                    THEN /\ waiting' = (waiting \cup {1})
                         /\ pc' = [pc EXCEPT ![self] = "Woken"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Collect"]
                         /\ UNCHANGED waiting
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, called, over, waits, gated, 
                              came, asks, fails, failed, mine, stops >>

Woken(self) == /\ pc[self] = "Woken"
               /\ 1 \notin waiting
               /\ pc' = [pc EXCEPT ![self] = "Last"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                               ready, taken1, top1, first1, seen1, busy, 
                               ending, joined, active, idle, waiting, called, 
                               over, waits, gated, came, asks, fails, failed, 
                               mine, stops >>

Collect(self) == /\ pc[self] = "Collect"
                 /\ Assert(waiting = {} /\ active = 0 /\ called = {} /\ ~gated /\ (mine[self] = None \/ ending), 
                           "Failure of assertion at line 135, column 7.")
                 /\ busy' = FALSE
                 /\ mine' = [mine EXCEPT ![self] = None]
                 /\ pc' = [pc EXCEPT ![self] = "Phase"]
                 /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                                 ready, taken1, top1, first1, seen1, ending, 
                                 joined, active, idle, waiting, called, over, 
                                 waits, gated, came, asks, fails, failed, 
                                 stops >>

Help(self) == /\ pc[self] = "Help"
              /\ self \in called \/ over
              /\ IF self \notin called
                    THEN /\ pc' = [pc EXCEPT ![self] = "Done"]
                         /\ UNCHANGED called
                    ELSE /\ called' = called \ {self}
                         /\ pc' = [pc EXCEPT ![self] = "Visit"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, over, waits, 
                              gated, came, asks, fails, failed, mine, stops >>

Visit(self) == /\ pc[self] = "Visit"
               /\ IF mine[self] # None
                     THEN /\ there' = [there EXCEPT ![mine[self] % Ring] = mine[self] + 1]
                          /\ IF mine[self] = taken
                                THEN /\ IF waits
                                           THEN /\ waits' = FALSE
                                                /\ came' = TRUE
                                                /\ gated' = FALSE
                                           ELSE /\ TRUE
                                                /\ UNCHANGED << waits, gated, 
                                                                came >>
                                ELSE /\ TRUE
                                     /\ UNCHANGED << waits, gated, came >>
                     ELSE /\ TRUE
                          /\ UNCHANGED << there, waits, gated, came >>
               /\ IF Known(0)
                     THEN /\ \E n \in 1 .. Min(Share, ready - next):
                               /\ mine' = [mine EXCEPT ![self] = begun]
                               /\ from' = [from EXCEPT ![begun % Ring] = next]
                               /\ to' = [to EXCEPT ![begun % Ring] = next + n]
                               /\ begun' = begun + 1
                               /\ next' = next + n
                          /\ pc' = [pc EXCEPT ![self] = "Work"]
                          /\ UNCHANGED << idle, waiting >>
                     ELSE /\ IF ending
                                THEN /\ mine' = [mine EXCEPT ![self] = None]
                                     /\ pc' = [pc EXCEPT ![self] = "Leave"]
                                     /\ UNCHANGED << idle, waiting >>
                                ELSE /\ mine' = [mine EXCEPT ![self] = None]
                                     /\ idle' = idle + 1
                                     /\ waiting' = (waiting \cup {self})
                                     /\ pc' = [pc EXCEPT ![self] = "Sleep"]
                          /\ UNCHANGED << from, to, begun, next >>
               /\ UNCHANGED << more, taken, ready, taken1, top1, first1, seen1, 
                               busy, ending, joined, active, called, over, 
                               asks, fails, failed, stops >>

Work(self) == /\ pc[self] = "Work"
              /\ \/ /\ pc' = [pc EXCEPT ![self] = "Visit"]
                    /\ UNCHANGED <<fails, failed, mine>>
                 \/ /\ fails < Fails
                    /\ fails' = fails + 1
                    /\ failed' = TRUE
                    /\ mine' = [mine EXCEPT ![self] = None]
                    /\ pc' = [pc EXCEPT ![self] = "Fall"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, ending, 
                              joined, active, idle, waiting, called, over, 
                              waits, gated, came, asks, stops >>

Fall(self) == /\ pc[self] = "Fall"
              /\ IF ~ending
                    THEN /\ ending' = TRUE
                         /\ waiting' = {}
                         /\ IF waits
                               THEN /\ waits' = FALSE
                                    /\ came' = TRUE
                                    /\ gated' = FALSE
                               ELSE /\ TRUE
                                    /\ UNCHANGED << waits, gated, came >>
                    ELSE /\ TRUE
                         /\ UNCHANGED << ending, waiting, waits, gated, came >>
              /\ pc' = [pc EXCEPT ![self] = "Leave"]
              /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                              taken1, top1, first1, seen1, busy, joined, 
                              active, idle, called, over, asks, fails, failed, 
                              mine, stops >>

Sleep(self) == /\ pc[self] = "Sleep"
               /\ self \notin waiting
               /\ idle' = idle - 1
               /\ pc' = [pc EXCEPT ![self] = "Visit"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                               ready, taken1, top1, first1, seen1, busy, 
                               ending, joined, active, waiting, called, over, 
                               waits, gated, came, asks, fails, failed, mine, 
                               stops >>

Leave(self) == /\ pc[self] = "Leave"
               /\ active' = active - 1
               /\ IF active' = 0
                     THEN /\ waiting' = {}
                     ELSE /\ TRUE
                          /\ UNCHANGED waiting
               /\ pc' = [pc EXCEPT ![self] = "Help"]
               /\ UNCHANGED << more, from, to, there, begun, next, taken, 
                               ready, taken1, top1, first1, seen1, busy, 
                               ending, joined, idle, called, over, waits, 
                               gated, came, asks, fails, failed, mine, stops >>

w(self) == Begin(self) \/ Phase(self) \/ Take(self) \/ Tells(self)
              \/ Look(self) \/ Enter(self) \/ Gate(self) \/ Gated(self)
              \/ Make(self) \/ Give(self) \/ Use(self) \/ Failed(self)
              \/ End(self) \/ Last(self) \/ Woken(self) \/ Collect(self)
              \/ Help(self) \/ Visit(self) \/ Work(self) \/ Fall(self)
              \/ Sleep(self) \/ Leave(self)

Main == /\ pc[0] = "Main"
        /\ IF stops < Stops
              THEN /\ stops' = stops + 1
                   /\ IF busy /\ ~ending
                         THEN /\ ending' = TRUE
                              /\ waiting' = {}
                              /\ IF waits
                                    THEN /\ waits' = FALSE
                                         /\ came' = TRUE
                                         /\ gated' = FALSE
                                    ELSE /\ TRUE
                                         /\ UNCHANGED << waits, gated, came >>
                         ELSE /\ TRUE
                              /\ UNCHANGED << ending, waiting, waits, gated, 
                                              came >>
                   /\ pc' = [pc EXCEPT ![0] = "Main"]
              ELSE /\ pc' = [pc EXCEPT ![0] = "Done"]
                   /\ UNCHANGED << ending, waiting, waits, gated, came, stops >>
        /\ UNCHANGED << more, from, to, there, begun, next, taken, ready, 
                        taken1, top1, first1, seen1, busy, joined, active, 
                        idle, called, over, asks, fails, failed, mine >>

main == Main

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == /\ \A self \in ProcSet: pc[self] = "Done"
               /\ UNCHANGED vars

Next == main
           \/ (\E self \in Worker: w(self))
           \/ Terminating

Spec == Init /\ [][Next]_vars

Termination == <>(\A self \in ProcSet: pc[self] = "Done")

\* END TRANSLATION 
=============================================================================
