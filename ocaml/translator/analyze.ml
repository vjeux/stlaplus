(* What functions do and need: which variables of outer functions, whether they allocate or raise, and which
   variables the collector must see. *)

open Ir

(* ---------------------------------------------------------------- walking *)

let rec iter_exp f e = f e; iter_sub f e

and iter_sub f e =
  let g = iter_exp f in
  match e.d with
  | Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Glob _ | FnVal _ | Trap _ | StandIn _ -> ()
  | Named (_, a) | Object (a, _) | Ivar (a, _) -> g a
  | Methods l -> List.iter (fun (_, a) -> g a) l
  | SetIvar (a, _, b) -> g a; g b
  | Call (_, l) | Op (_, l) | Block (_, _, l) -> List.iter g l
  | Apply (a, l) | Send (a, _, l) | List (l, a) -> g a; List.iter g l
  | Let (_, a, b) | Seq (a, b) | And (a, b) | Or (a, b) | While (a, b) | Try (a, _, b) -> g a; g b
  | LetFun (_, a) | Assign (_, a) | Raise a | Conv a | SetGlob (_, a) | Test (a, _) -> g a
  | If (a, b, c) | For (_, a, b, _, c) -> g a; g b; g c
  | Cases l -> List.iter (iter_step f) l

and iter_step f = function
  | When (c, l) -> iter_exp f c; List.iter (iter_step f) l
  | Switch (e, arms, _) -> iter_exp f e; List.iter (fun (_, l) -> List.iter (iter_step f) l) arms
  | Attempt (_, e, _, l) -> iter_exp f e; List.iter (iter_step f) l
  | Bind (_, e) | Done e -> iter_exp f e

(* ---------------------------------------------------------------- variables that nobody uses *)

let uses : (int, int) Hashtbl.t = Hashtbl.create 1000
let count v = try Hashtbl.find uses v.vid with Not_found -> 0

let count_uses e =
  iter_exp
    (fun e -> match e.d with Var v | Assign (v, _) -> Hashtbl.replace uses v.vid (1 + count v) | _ -> ())
    e

(** Whether an expression can be left out if its value is not needed. *)
let rec droppable e =
  match e.d with
  | Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Glob _ | FnVal _ -> true
  | Op (o, l) -> (not (o.oeff.fail || o.oeff.wr || o.oeff.os)) && List.for_all droppable l
  | Block (_, _, l) -> List.for_all droppable l
  | List (l, a) -> List.for_all droppable (a :: l)
  | Conv a | Test (a, _) -> droppable a
  | And (a, b) | Or (a, b) -> droppable a && droppable b
  | If (a, b, c) -> droppable a && droppable b && droppable c
  | _ -> false

(** Whether one sees at once that an expression always raises an exception. *)
let rec never e =
  match e.d with
  | Raise _ | Trap _ -> true
  | Seq (a, b) | Let (_, a, b) -> never a || never b
  | LetFun (_, b) -> never b
  | If (c, a, b) -> never c || (never a && never b)
  | Try (a, _, b) -> never a && never b
  | Cases l -> not (gives l || ends l)
  | _ -> false

(** Whether some of the steps can give a value. *)
and gives = function
  | [] -> false
  | Bind (_, a) :: l -> (not (never a)) && gives l
  | Done a :: _ -> not (never a)
  | When (c, l) :: rest -> (not (never c)) && (gives l || gives rest)
  | Switch (e, arms, _) :: rest -> (not (never e)) && (List.exists (fun (_, l) -> gives l) arms || gives rest)
  | Attempt (_, e, _, l) :: rest -> gives l || ((not (never e)) && gives rest)

(** Whether one can come to the end of the steps. *)
and ends = function
  | [] -> true
  | Done _ :: _ -> false
  | Bind (_, a) :: l -> (not (never a)) && ends l
  | [ Switch (_, arms, true) ] -> List.exists (fun (_, l) -> ends l) arms
  | _ :: l -> ends l

(** Blood refuses code that cannot be reached. Of the operands [l], in the order in which they are evaluated, nothing is left
    behind the first one that always raises. *)
let cut_at ?(behind = []) e l =
  let rec go = function
    | [] -> None
    | a :: rest when never a -> Check.excuse_behind a rest; Some (a, coerce e.r a)
    | a :: l -> Option.map (fun (x, k) -> x, { k with d = Seq (coerce U a, k); ef = None; n = fresh () }) (go l)
  in
  match go l with
  | Some (a, k) ->
      Check.excuse_behind a behind;
      if Check.kind e <> None then Check.excuse_node "stand behind something that always raises" e;
      k
  | None -> e

let cut e =
  match e.d with
  | Seq (a, b) | Let (_, a, b) | And (a, b) | Or (a, b) | While (a, b) -> cut_at e [ a ] ~behind:[ b ]
  | If (a, b, c) -> cut_at e [ a ] ~behind:[ b; c ]
  | Conv a | Test (a, _) | Assign (_, a) | SetGlob (_, a) | Raise a | Ivar (a, _) -> cut_at e [ a ]
  | Call (_, l) | Op (_, l) | Block (_, _, l) -> cut_at e (List.rev l)
  | List (l, a) -> cut_at e (a :: List.rev l)
  | Apply (a, l) -> cut_at e (List.rev l @ [ a ])
  | Send (a, _, l) -> cut_at e (a :: List.rev l)
  | SetIvar (a, _, b) -> cut_at e [ b; a ]
  | For (_, a, b, _, c) -> cut_at e [ a; b ] ~behind:[ c ]
  | Cases (Attempt (_, a, x, l) :: rest) when never a ->
      Check.excuse_behind a [ mk U (Cases rest) ];
      { e with d = Try (coerce e.r a, x, { e with d = Cases l; ef = None }); ef = None }
  | _ -> e

(** Blood does not know the type of an operation on literals alone, so the first one names it. *)
let rec literal e = match e.d with Int _ | Char _ | Float _ | Const (Cint _) -> true | Conv a -> literal a | _ -> false

let rec with_type r e =
  let named s = { e with r; d = Named ((if s.[0] = '-' then "(" ^ s ^ ")" else s), e) } in
  match e.d with
  | (Int n | Const (Cint n)) when r = I -> named (Printf.sprintf "%di64" n)
  | Char c when r = I -> named (Printf.sprintf "%di64" (Char.code c))
  | Float s when r = F && Float.is_integer (float_of_string s) && Float.abs (float_of_string s) < 1e15 -> named (Printf.sprintf "%.1ff64" (float_of_string s))
  | Conv a when a.r = r -> with_type r a
  | If (c, a, b) -> { e with r; d = If (c, with_type r a, b) }
  | _ -> e

(* Literals between which a condition chooses. Blood knows their type if the result has the same. *)
let chosen e = match e.d with If (_, a, b) -> literal a && literal b | _ -> false

let known = "are literals that are matched, so the answer is known"

let rec clean e =
  match e.d with
  | Let (v, a, ({ d = Var w; _ } as b)) when v == w && not v.vmut -> Check.excuse "only say the name of a value that is the result" b; { (coerce v.vrepr (clean a)) with loc = e.loc }
  | Let (v, a, b) when count v = 0 && droppable a -> Check.excuse_unused a; clean b
  | Seq (a, b) when droppable a -> Check.excuse_unused a; clean b
  | _ -> cut (clean_ e)

and clean_ e =
  let c = clean in
  let d =
    match e.d with
    | Let (v, a, b) when count v = 0 && not v.vmut && v.vrepr <> U -> Seq (coerce U (c a), c b)
    | Let (v, a, b) -> Let (v, c a, c b)
    | Seq (a, b) -> Seq (c a, c b)
    | Call (f, l) -> Call (f, List.map c l)
    | Op (o, a :: l) when List.for_all literal (a :: l) -> Op (o, with_type (List.hd o.args) a :: l)
    | Op (o, l) when o.res <> I && List.exists chosen l -> Op (o, List.map2 (fun r a -> if chosen a then with_type r (c a) else c a) o.args l)
    | Op (o, l) -> Op (o, List.map c l)
    | Block (t, n, l) -> Block (t, n, List.map c l)
    | Apply (a, l) -> Apply (c a, List.map c l)
    | Send (a, n, l) -> Send (c a, n, List.map c l)
    | List (l, a) -> List (List.map c l, c a)
    | And (a, b) -> And (c a, c b)
    | Or (a, b) -> Or (c a, c b)
    | While (a, b) -> While (c a, c b)
    | Try (a, v, b) -> Try (c a, v, c b)
    | LetFun (l, a) -> LetFun (l, c a)
    | Assign (v, a) -> Assign (v, c a)
    | Raise a -> Raise (c a)
    | Conv a -> Conv (c a)
    | SetGlob (g, a) -> SetGlob (g, c a)
    | Methods l -> Methods (List.map (fun (n, a) -> n, c a) l)
    | Object (a, l) -> Object (c a, l)
    | Ivar (a, n) -> Ivar (c a, n)
    | SetIvar (a, n, b) -> SetIvar (c a, n, c b)
    | Test (({ d = Int _ | Char _; _ } as a), l) when List.for_all (function Lint _ | Lchar _ -> true | _ -> false) l ->
        (* The code of a character is a number too. *)
        let value = match a.d with Int n -> n | Char ch -> Char.code ch | _ -> assert false in
        Check.excuse_unused ~why:known a;
        Bool (List.exists (function Lint n -> n = value | Lchar ch -> Char.code ch = value | _ -> false) l)
    | Test (a, l) -> Test (c a, l)
    | If (a, b, d) -> If (c a, c b, c d)
    | For (v, a, b, u, d) -> For (v, c a, c b, u, c d)
    | Cases l -> Cases (coerce_steps e.r (clean_steps l))
    | d -> d
  in
  match e.d, d with
  | _, Cases [ Done x ] -> coerce e.r x
  | _, Cases (Bind (v, a) :: l) -> mk ~loc:a.loc e.r (Let (v, a, clean { e with d = Cases l; ef = None }))
  | _, Cases [ When (x, [ Done a ]); Done b ] -> mk ~loc:e.loc e.r (If (x, a, b))
  | (Let _ | Seq _), _ when d != e.d -> (
      (* The representation is the one of what is left. *)
      match d with
      | Let (_, _, b) | Seq (_, b) -> { e with d; r = b.r; ef = None }
      | _ -> { e with d; ef = None })
  | _ -> { e with d; ef = None }

and clean_steps = function
  | [] -> []
  | Bind (v, a) :: l when count v = 0 && droppable a -> Check.excuse_unused a; clean_steps l
  | ((Bind (_, a) | When (a, _) | Switch (a, _, _)) as s) :: l when never a ->
      Check.excuse_behind a [ mk U (Cases ((match s with When (_, l) -> l | Switch (_, arms, _) -> List.concat_map snd arms | _ -> []) @ l)) ];
      [ Done (clean a) ]
  | Bind (v, a) :: l -> Bind (v, clean a) :: clean_steps l
  | When (c, s) :: l -> When (clean c, clean_steps s) :: clean_steps l
  | Switch (e, arms, k) :: l -> Switch (clean e, List.map (fun (ls, s) -> ls, clean_steps s) arms, k) :: clean_steps l
  | Attempt (v, e, x, s) :: l -> Attempt (v, clean e, x, clean_steps s) :: clean_steps l
  | Done e :: l ->
      if l <> [] then Check.excuse_steps [ Done e ] l;
      [ Done (clean e) ]

let clean_all (fs : fn list) =
  (* Dropping one variable can make another one useless. Functions inside of others use their variables too. *)
  let size () = Hashtbl.reset uses; List.iter (fun f -> count_uses f.body) fs; Hashtbl.fold (fun _ n s -> n + s) uses 0 in
  let rec go n before =
    List.iter (fun f -> f.body <- clean f.body) fs;
    let after = size () in
    if after < before && n < 10 then go (n + 1) after
  in
  go 0 (size ())

(* ---------------------------------------------------------------- free variables *)

module S = Set.Make (Int)
module M = Map.Make (Int)

type info = { mutable refs : var M.t; mutable bound : S.t; mutable calls : fn list; mutable values : fn list; mutable locals : fn list }

let info_of (f : fn) =
  let i = { refs = M.empty; bound = S.empty; calls = []; values = []; locals = [] } in
  let bind v = i.bound <- S.add v.vid i.bound in
  let use v = if not (M.mem v.vid i.refs) then i.refs <- M.add v.vid v i.refs in
  List.iter bind f.params;
  let rec step = function
    | Bind (v, _) -> bind v
    | Attempt (v, _, x, l) -> bind v; bind x; List.iter step l
    | When (_, l) -> List.iter step l
    | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter step l) arms
    | Done _ -> ()
  in
  iter_exp
    (fun e ->
      match e.d with
      | Var v -> use v
      | Assign (v, _) -> use v
      | Let (v, _, _) | For (v, _, _, _, _) | Try (_, v, _) -> bind v
      | LetFun (l, _) -> List.iter (fun g -> g.named <- true; bind g.cvar) l; i.locals <- l @ i.locals
      | Call (g, _) -> i.calls <- g :: i.calls
      | FnVal g -> i.values <- g :: i.values
      | Cases l -> List.iter step l
      | _ -> ())
    f.body;
  i

(** Whether a function waits for a function that is not known. *)
let waits (f : fn) =
  let last = Hashtbl.create 5 and r = ref false in
  let rec go e =
    match e.d with
    | Apply _ | Send _ -> Hashtbl.replace last e.n ()
    | Conv a | And (_, a) | Or (_, a) -> go a
    | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) -> go b
    | If (_, a, b) -> go a; go b
    | Cases l -> List.iter step l
    | _ -> ()
  and step = function
    | Done e -> go e
    | When (_, l) | Attempt (_, _, _, l) -> List.iter step l
    | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter step l) arms
    | Bind _ -> ()
  in
  go f.body;
  iter_exp (fun e -> match e.d with (Apply _ | Send _) when not (Hashtbl.mem last e.n) -> r := true | _ -> ()) f.body;
  !r

(** The functions that can call themselves without a jump, directly or through others that are known. *)
let recursive (fs : fn list) =
  let edges f =
    let jumps = Hashtbl.create 5 and out = ref [] in  (* the last calls of the function itself and of its circle *)
    let rec go e =
      match e.d with
      | Call (g, _) -> if g == f || (match f.group with Some c -> List.memq g c.members | None -> false) then Hashtbl.replace jumps e.n ()
      | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) | And (_, b) | Or (_, b) -> go b
      | If (_, a, b) -> go a; go b
      | Cases l -> List.iter step l
      | _ -> ()
    and step = function
      | Done e -> go e
      | When (_, l) | Attempt (_, _, _, l) -> List.iter step l
      | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter step l) arms
      | Bind _ -> ()
    in
    go f.body;
    iter_exp (fun e -> match e.d with Call (g, _) when not (Hashtbl.mem jumps e.n || List.memq g !out) -> out := g :: !out | _ -> ()) f.body;
    !out
  in
  let index = Hashtbl.create 1000 and low = Hashtbl.create 1000 and on = Hashtbl.create 1000 in
  let n = ref 0 and stack = ref [] and found = ref [] in
  let get t f = Hashtbl.find t f.fid in
  let rec go f =
    Hashtbl.replace index f.fid !n;
    Hashtbl.replace low f.fid !n;
    incr n;
    stack := f :: !stack;
    Hashtbl.replace on f.fid ();
    let l = edges f in
    List.iter
      (fun g ->
        if not (Hashtbl.mem index g.fid) then (go g; Hashtbl.replace low f.fid (min (get low f) (get low g)))
        else if Hashtbl.mem on g.fid then Hashtbl.replace low f.fid (min (get low f) (get index g)))
      l;
    if get low f = get index f then begin
      let rec pop acc = match !stack with g :: r -> stack := r; Hashtbl.remove on g.fid; if g == f then g :: acc else pop (g :: acc) | [] -> acc in
      let c = pop [] in
      if List.length c > 1 || List.memq f l then found := c @ !found
    end
  in
  List.iter (fun f -> if not (Hashtbl.mem index f.fid) then go f) fs;
  !found

(** Finds the variables of outer functions that each function needs. The functions are those of one unit. *)
let lift (fs : fn list) =
  let infos = List.map (fun f -> f, info_of f) fs in
  let changed = ref true in
  let free : (int, var M.t) Hashtbl.t = Hashtbl.create 100 in
  let get g = try Hashtbl.find free g.fid with Not_found -> M.empty in
  let outside i m = M.filter (fun k _ -> not (S.mem k i.bound)) m in
  while !changed do
    changed := false;
    List.iter
      (fun (f, i) ->
        let m = ref (outside i i.refs) in
        let add x = m := M.union (fun _ a _ -> Some a) !m (outside i x) in
        List.iter (fun g -> add (get g)) i.calls;
        (* The closures of local functions are made here. *)
        List.iter (fun g -> if g.valued then add (get g)) i.locals;
        List.iter (fun g -> let fr = get g in if not (M.is_empty fr) then if g.named then add (M.singleton g.cvar.vid g.cvar) else add fr) i.values;
        if M.cardinal !m > M.cardinal (get f) then begin
          Hashtbl.replace free f.fid !m;
          changed := true
        end)
      infos
  done;
  List.iter (fun f -> f.free <- List.map snd (M.bindings (get f))) fs;
  List.iter
    (fun f ->
      List.iter (fun v -> if v.vmut then failwith (Printf.sprintf "%s captures the variable %s" f.fname v.vname)) f.free)
    fs

(* ---------------------------------------------------------------- effects *)

let changes = ref false

let rec eff e =
  match e.ef with
  | Some x -> x
  | None ->
      let x = eff0 e in
      e.ef <- Some x;
      x

and effs l = List.fold_left (fun a e -> join a (eff e)) pure l

and eff0 e =
  match e.d with
  | Var v -> if v.vmut then { pure with rd = true } else pure
  | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Trap _ -> pure
  | Glob _ -> { pure with vm = true }
  | FnVal f -> if f.free <> [] && not f.named then { pure with vm = true; gc = true } else pure
  | Call (f, l) -> join f.feff (effs l)
  | Apply (a, l) | Send (a, _, l) -> ignore (effs (a :: l)); any
  | Op (o, l) -> join o.oeff (effs l)
  | Block (_, _, l) -> join { pure with vm = true; gc = true } (effs l)
  | List (l, a) -> join { pure with vm = true; gc = true } (effs (a :: l))
  | Let (_, a, b) | Seq (a, b) | And (a, b) | Or (a, b) | While (a, b) -> join (eff a) (eff b)
  | LetFun (l, b) -> join (if List.exists (fun f -> f.valued && f.free <> []) l then { pure with vm = true; gc = true } else pure) (eff b)
  | StandIn _ -> { pure with vm = true; gc = true }
  | Assign (_, a) -> join { pure with wr = true } (eff a)
  | If (a, b, c) | For (_, a, b, _, c) -> join (eff a) (join (eff b) (eff c))
  | Cases l -> eff_steps l
  | Try (a, _, b) -> let x = eff a in if x.fail then join { x with fail = false } (eff b) else x
  | Raise a -> join { pure with fail = true } (eff a)
  | Conv a -> (
      match a.r, e.r with
      | F, V -> join { pure with vm = true; gc = true } (eff a)
      | V, F -> join { pure with vm = true } (eff a)
      | _ -> eff a)
  | SetGlob (_, a) -> join { pure with vm = true; wr = true } (eff a)
  | Methods _ | Object _ | Ivar _ | SetIvar _ -> assert false (* gone, see [Program.classes] *)
  | Test (a, ls) -> join (if List.exists (function Lcon (_, k) -> k land 1 = 0 | Lvariant _ -> true | _ -> false) ls then { pure with vm = true } else pure) (eff a)

and eff_steps l = List.fold_left (fun x s -> join x (eff_step s)) pure l

and eff_step = function
  | When (c, l) -> join (eff c) (eff_steps l)
  | Switch (e, arms, _) -> List.fold_left (fun x (ls, l) -> join (join x (eff (mk B (Test (e, ls))))) (eff_steps l)) (eff e) arms
  | Attempt (_, e, _, l) -> let x = eff e in if x.fail then join { x with fail = false } (eff_steps l) else x
  | Bind (_, e) | Done e -> eff e

let forget f = iter_exp (fun e -> e.ef <- None) f.body

(** What each function can do, for the whole program. *)
let effects (fs : fn list) =
  let again = ref true in
  while !again do
    again := false;
    List.iter
      (fun f ->
        forget f;
        let x = eff f.body in
        let x = join x f.feff in
        if x <> f.feff then (f.feff <- x; again := true))
      fs
  done;
  List.iter (fun f -> forget f) fs

(** Refuses these guards if they can change something: a later case looks at what can change, see [Lower.any_cases]. The guards are
    as they were made at first, with objects still in them, but what the functions do that they call is known now. *)
let guards_that_change ~refuse l =
  let changes g =
    let found = ref false in
    iter_exp
      (fun e ->
        match e.d with
        | Call (f, _) -> if f.feff.wr then found := true
        | Op (o, _) -> if o.oeff.wr then found := true
        | Apply _ | Send _ | StandIn _ | Assign _ | SetGlob _ | Methods _ | Object _ | SetIvar _ -> found := true
        | Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Trap _ | Glob _ | FnVal _ | Block _ | List _ | Let _ | Seq _ | And _ | Or _ | While _
        | LetFun _ | If _ | For _ | Cases _ | Try _ | Raise _ | Conv _ | Ivar _ | Test _ -> ())
      g;
    !found
  in
  List.iter (fun ((loc : Location.t), g) -> if changes g then refuse loc "this guard can change something, and a later case looks at a mutable field or an array") l

(** Takes out handlers of what cannot fail. Says whether there were any. *)
let handlers_away (fs : fn list) =
  let found = ref false in
  let away e =
    match e.d with
    | Try (a, x, h) when not (eff a).fail ->
        found := true;
        Check.excuse "are in handlers of something that cannot fail" h;
        Check.excuse_handler "are in handlers of something that cannot fail" x;
        coerce e.r a
    | Cases (Attempt (v, a, x, h) :: l) when not (eff a).fail ->
        found := true;
        Check.excuse "are in handlers of something that cannot fail" { e with d = Cases h };
        Check.excuse_handler "are in handlers of something that cannot fail" x;
        let rest = { e with d = Cases l; ef = None } in
        { e with d = (if v.vrepr = U then Seq (a, rest) else Let (v, a, rest)); ef = None }
    | _ -> e
  in
  List.iter (fun f -> f.body <- map away f.body) fs;
  if !found then List.iter (fun f -> f.feff <- pure) fs;
  !found

(* ---------------------------------------------------------------- the order of operands *)

type plan = { first : (int * exp) list;  (** need variables of their own, in the order in which they are evaluated *) main : int  (** evaluated last, where it stands; -1 if there is none *) }

(** Written where it stands without doing anything. A closure with variables of its own has to be allocated. *)
let still e = simple e && match e.d with FnVal f -> f.free = [] || f.named | _ -> true

(** Whether nobody can notice which of two expressions is evaluated first. *)
let any_order a b =
  let x = eff a and y = eff b in
  let acts e = e.wr || e.os in
  let meet x y = (acts x && (acts y || y.rd || y.fail)) || (x.fail && y.fail) in
  not (meet x y || meet y x)

(** A value that comes from the heap when it is evaluated. A collection may move the block, and nobody would tell the place where
    the value waits. Variables are different: the collector knows those that are needed later, and leaves their blocks alone. *)
let loose a =
  a.r = V && (not (still a)) && match a.d with Conv { r = I | B; _ } -> false | _ -> true

(** Decides how to evaluate operands from right to left, although Blood goes from left to right. With [func] the last one is
    a function that is not known: it is evaluated after its arguments, and stands before them in the text. *)
let rec plan ?(front = false) ?(func = false) (args : exp list) =
  let p = plan0 ~front ~func args in
  let n = List.length args in
  let place i = if func && i = n - 1 then -1 else i in
  if p.main < 0 then p
  else
    let m = List.nth args p.main in
    let waits i a = i <> p.main && (not (List.mem_assoc i p.first)) && place i < place p.main && loose a in
    if (eff m).gc && List.exists Fun.id (List.mapi waits args) then { first = p.first @ [ p.main, m ]; main = -1 } else p

and plan0 ~front ~func (args : exp list) =
  let l = List.mapi (fun i a -> i, a) args in
  let active = List.filter (fun (_, a) -> (not (still a)) && let e = eff a in e.gc || e.fail || e.wr || e.rd || e.os) l in
  match active with
  | [] -> { first = []; main = -1 }
  | [ (i, _) ] -> { first = []; main = i }
  | _ ->
      let es = List.map (fun (_, a) -> eff a) active in
      let quiet = List.for_all (fun e -> not (e.gc || e.wr || e.os)) es in
      if quiet && List.length (List.filter (fun e -> e.fail) es) <= 1 then { first = []; main = -1 }
      else if front then
        (* The first operand comes first, then the others from right to left. *)
        match active with
        | ((0, _) as a) :: rest -> ( match List.rev rest with [] -> { first = []; main = 0 } | rest -> let r = List.rev rest in { first = a :: List.rev (List.tl r); main = fst (List.hd r) })
        | _ -> { first = List.rev (List.tl active); main = fst (List.hd active) }
      else if func && fst (List.hd (List.rev active)) = List.length args - 1 then { first = List.tl (List.rev active); main = List.length args - 1 }
      else { first = List.rev (List.tl active); main = fst (List.hd active) }

(* ---------------------------------------------------------------- what the collector must see *)

(* Variables are given by number; [table] knows them. *)
let table : (int, var) Hashtbl.t = Hashtbl.create 1000
let handlers = ref S.empty

let marked : (int, unit) Hashtbl.t ref = ref (Hashtbl.create 1)
let mark after = S.iter (fun k -> Hashtbl.replace !marked k ()) (S.union after !handlers)
let one v = if v.vrepr = V then (Hashtbl.replace table v.vid v; S.singleton v.vid) else S.empty
let ones l = List.fold_left (fun s v -> S.union s (one v)) S.empty l
let without v s = S.remove v.vid s

let rec vars e =
  (* All variables that an expression reads. *)
  let s = ref S.empty in
  iter_exp
    (fun e ->
      match e.d with
      | Var v -> s := S.union !s (one v)
      | Call (f, _) -> s := S.union !s (ones f.free)
      | FnVal f -> s := S.union !s (captured f)
      | LetFun (l, _) -> List.iter (fun f -> if f.valued then s := S.union !s (ones f.free)) l
      | _ -> ())
    e;
  !s

and captured f = if f.free = [] then S.empty else if f.named then one f.cvar else ones f.free

(** A closure that takes numbers with a fraction along: they become blocks before the closure is made. *)
let boxes f = List.exists (fun v -> v.vrepr = F) f.free

let rec live self ~tail e after =
  let live_ = live self ~tail:false in
  let gc e = (eff e).gc in
  match e.d with
  | Var v -> S.union (one v) after
  | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Glob _ -> after
  | Trap _ -> S.empty
  | StandIn _ -> mark after; after
  | FnVal f ->
      if f.free <> [] && not f.named then mark (if boxes f then S.union (ones f.free) after else after);
      S.union (captured f) after
  | Call (f, l) when tail && f == self ->
      (* Back to the start of the function: only what does not change is needed after the arguments. *)
      let same = List.concat (List.map2 (fun p a -> match a.d with Var v when v == p -> [ p ] | _ -> []) f.params l) in
      operands self l (S.union (ones f.free) (ones same))
  | Call (f, l) ->
      if f.feff.gc then mark after;
      operands self l (S.union (ones f.free) after)
  | Op (o, l) ->
      if o.oeff.gc then mark after;
      operands self l after
  | Block (_, _, l) -> mark after; operands self l after
  | List (l, a) -> mark after; operands self (l @ [ a ]) after
  | Apply (a, l) -> mark after; operands self ~func:true (l @ [ a ]) after
  | Send (a, _, l) -> mark after; operands self ~front:true (a :: l) after
  | Let (v, a, b) ->
      let s = live self ~tail b after in
      if v.vmut && v.vrepr = V && gc b then Hashtbl.replace !marked v.vid ();
      live_ a (without v s)
  | Seq (a, b) -> live_ a (live self ~tail b after)
  | And (a, b) | Or (a, b) -> live_ a (S.union after (live_ b after))
  | If (c, a, b) -> live_ c (S.union (live self ~tail a after) (live self ~tail b after))
  | LetFun (l, b) ->
      let s = live self ~tail b after in
      List.fold_left
        (fun s f ->
          let s = without f.cvar s in
          if f.valued && f.free <> [] then (mark (if boxes f then S.union (ones f.free) s else s); S.union s (List.fold_left (fun s f -> without f.cvar s) (ones f.free) l)) else s)
        s (List.rev l)
  | Assign (v, a) -> live_ a (S.union (one v) after)
  | While (c, b) ->
      let s = S.union after (S.union (vars c) (vars b)) in
      if gc c || gc b then mark (S.inter s s);
      ignore (live_ b s);
      ignore (live_ c s);
      s
  | For (v, lo, hi, _, b) ->
      let s = without v (S.union after (vars b)) in
      if gc b then mark s;
      ignore (live_ b s);
      live_ lo (live_ hi s)
  | Try (a, x, h) ->
      let s = without x (live self ~tail h after) in
      let old = !handlers in
      handlers := S.union s old;
      let r = live_ a after in
      handlers := old;
      S.union r s
  | Raise a -> live_ a S.empty
  | Conv a ->
      if a.r = F && e.r = V then mark after;
      live_ a after
  | SetGlob (_, a) | Test (a, _) -> live_ a after
  | Methods _ | Object _ | Ivar _ | SetIvar _ -> assert false
  | Cases l -> steps self ~tail l after S.empty

and steps self ~tail l after fall =
  match l with
  | [] -> fall
  | s :: rest -> (
      let r = match s with Done _ -> S.empty | _ -> steps self ~tail rest after fall in
      match s with
      | Done e -> live self ~tail e after
      | When (c, l) -> live self ~tail:false c (S.union (steps self ~tail l after r) r)
      | Switch (e, arms, _) -> live self ~tail:false e (List.fold_left (fun s (_, l) -> S.union s (steps self ~tail l after r)) r arms)
      | Bind (v, a) -> live self ~tail:false a (without v r)
      | Attempt (v, e, x, l) ->
          let h = without x (steps self ~tail l after S.empty) in
          let old = !handlers in
          handlers := S.union h old;
          let r = live self ~tail:false e (without v r) in
          handlers := old;
          S.union r h)

and operands self ?(front = false) ?(func = false) args after =
  let p = plan ~front ~func args in
  let done_ = List.map fst p.first in
  (* What is not evaluated beforehand is read when everything else is done. *)
  let s = ref after in
  List.iteri (fun i a -> if i <> p.main && not (List.mem i done_) then s := S.union !s (live self ~tail:false a S.empty)) args;
  if p.main >= 0 then s := live self ~tail:false (List.nth args p.main) !s;
  List.iter (fun (_, a) -> s := live self ~tail:false a !s) (List.rev p.first);
  !s

(** Whether a function calls itself in a tail position. *)
let rec tail_calls self e =
  match e.d with
  | Call (f, _) -> f == self
  | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) -> tail_calls self b
  | If (_, a, b) -> tail_calls self a || tail_calls self b
  | And (_, b) | Or (_, b) -> tail_calls self b
  | Cases l -> List.exists (tail_step self) l
  | _ -> false

and tail_step self = function
  | Done e -> tail_calls self e
  | When (_, l) | Attempt (_, _, _, l) -> List.exists (tail_step self) l
  | Switch (_, arms, _) -> List.exists (fun (_, l) -> List.exists (tail_step self) l) arms
  | Bind _ -> false

(** The functions that a function calls as the last thing it does. *)
let last_calls f =
  let r = ref [] in
  let rec go e =
    match e.d with
    | Call (g, _) -> if not (List.memq g !r) then r := g :: !r
    | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) -> go b
    | If (_, a, b) -> go a; go b
    | And (_, b) | Or (_, b) -> go b
    | Cases l -> List.iter step l
    | _ -> ()
  and step = function
    | Done e -> go e
    | When (_, l) | Attempt (_, _, _, l) -> List.iter step l
    | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter step l) arms
    | Bind _ -> ()
  in
  go f.body;
  List.rev !r

(** A function that is not known gives a word. If calling one is the last thing that a function does, OCaml jumps. Here this needs a
    function that gives the same word: with a result of another kind, or none, something is left to do after the call. The same then
    holds for the functions that call this one as the last thing they do. Those in [keep] stay as they are. Gives the functions that were
    changed. *)
let words ~keep (fs : fn list) =
  let unknown e = match e.d with Apply _ | Send _ -> true | Op (o, _) -> List.mem o.name [ "perform"; "runstack"; "resume"; "reperform" ] | _ -> false in
  (* A call whose value comes out as it is, or would, if the function gave a word. *)
  let last e =
    match e.d with
    | Conv a when a.r = V -> Some a
    | Conv { d = Call _; _ } when e.r = V -> Some e
    | Seq (a, { d = Unit; _ }) when a.r = V && not (Hashtbl.mem ignored a.n) -> Some a
    | Call _ -> Some e
    | _ when unknown e -> Some e
    | _ -> None
  in
  let rec exists p e =
    match last e, e.d with
    | Some a, _ when p a -> true
    | _, (Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) | And (_, b) | Or (_, b)) -> exists p b
    | _, Conv b when e.r = V -> exists p b
    | _, If (_, a, b) -> exists p a || exists p b
    | _, Cases l -> List.exists (exists_step p) l
    | _ -> false
  and exists_step p = function
    | Done e -> exists p e
    | When (_, l) | Attempt (_, _, _, l) -> List.exists (exists_step p) l
    | Switch (_, arms, _) -> List.exists (fun (_, l) -> List.exists (exists_step p) l) arms
    | Bind _ -> false
  in
  let changed = Hashtbl.create 1000 in
  let callers = Hashtbl.create 10000 in
  let todo = Queue.create () in
  let change f = if f.ret <> V && not (Hashtbl.mem changed f.fid || Hashtbl.mem keep f.fid) then (Hashtbl.replace changed f.fid f; Queue.add f todo) in
  List.iter
    (fun f ->
      if f.ret <> V then (if exists (fun a -> match a.d with Call (g, _) -> Hashtbl.add callers g.fid f; g.ret = V | _ -> unknown a) f.body then change f)
      else ignore (exists (fun a -> (match a.d with Conv { d = Call (g, _); _ } when a.r = V -> change g | _ -> ()); false) f.body))
    fs;
  while not (Queue.is_empty todo) do List.iter change (Hashtbl.find_all callers (Queue.pop todo).fid) done;
  Hashtbl.iter (fun _ f -> f.ret <- V) changed;
  (* The calls of these functions give a word now. *)
  let call e =
    match e.d with
    | Call (g, _) when g.ret = V && e.r <> V -> coerce e.r { e with r = V; ef = None }
    | Conv { d = Conv ({ d = Call (g, _); _ } as a); _ } when e.r = V && g.ret = V -> a
    | _ -> e in
  if Hashtbl.length changed > 0 then List.iter (fun f -> f.body <- map call f.body) fs;
  let rec word e =
    let give d = { e with d; r = V; ef = None } in
    let calls = exists (fun a -> match a.d with Call (g, _) -> g.ret = V | _ -> unknown a) in
    match last e, e.d with
    | Some ({ d = Conv { d = Call (g, l); _ }; _ } as a), _ when g.ret = V -> { a with d = Call (g, l); ef = None }
    | Some a, _ when a.r = V -> a
    | _, Let (v, a, b) -> give (Let (v, a, word b))
    | _, Seq (a, b) -> give (Seq (a, word b))
    | _, LetFun (l, b) -> give (LetFun (l, word b))
    | _, If (c, a, b) -> give (If (c, word a, word b))
    | _, Try (a, x, b) -> give (Try (coerce V a, x, word b))
    | _, And (a, b) when calls b -> give (If (a, word b, mk V (Const (Cint 0))))
    | _, Or (a, b) when calls b -> give (If (a, mk V (Const (Cint 1)), word b))
    | _, Cases l -> give (Cases (List.map word_step l))
    | _, Conv b when e.r = V && calls b -> word b
    | _ -> coerce V e
  and word_step = function
    | Done e -> Done (word e)
    | When (c, l) -> When (c, List.map word_step l)
    | Switch (e, arms, k) -> Switch (e, List.map (fun (ls, l) -> ls, List.map word_step l) arms, k)
    | Attempt (v, e, x, l) -> Attempt (v, e, x, List.map word_step l)
    | Bind _ as b -> b
  in
  List.iter (fun f -> if f.ret = V then f.body <- word f.body) fs;
  Hashtbl.fold (fun _ f l -> f :: l) changed []

(** The number of the group that a function is in, see [circles]. *)
let circle_of : (int, int) Hashtbl.t = Hashtbl.create 1000

(** The groups of functions that call each other as the last thing they do. *)
let circles (fs : fn list) =
  let index = Hashtbl.create 1000 and low = Hashtbl.create 1000 and on = Hashtbl.create 1000 in
  let n = ref 0 and stack = ref [] and out = ref [] in
  let get t f = Hashtbl.find t f.fid in
  let rec go f =
    Hashtbl.replace index f.fid !n;
    Hashtbl.replace low f.fid !n;
    incr n;
    stack := f :: !stack;
    Hashtbl.replace on f.fid ();
    List.iter
      (fun g ->
        if g.ret = f.ret then
          if not (Hashtbl.mem index g.fid) then (go g; Hashtbl.replace low f.fid (min (get low f) (get low g)))
          else if Hashtbl.mem on g.fid then Hashtbl.replace low f.fid (min (get low f) (get index g)))
      (last_calls f);
    if get low f = get index f then begin
      let rec pop acc = match !stack with g :: l -> stack := l; Hashtbl.remove on g.fid; if g == f then g :: acc else pop (g :: acc) | [] -> acc in
      let c = pop [] in
      if List.length c > 1 then (List.iter (fun g -> Hashtbl.replace circle_of g.fid f.fid) c; out := c :: !out)
    end
  in
  List.iter (fun f -> if not (Hashtbl.mem index f.fid) then go f) fs;
  List.rev !out

(** What stands to the right of [&&] and [||] is also the last thing a function does. If the function calls itself there, or
    another one of its circle, the operator becomes an [if], so that this can be a jump. *)
let jumps f =
  let jump g = g == f || match Hashtbl.find_opt circle_of f.fid with Some k -> Hashtbl.find_opt circle_of g.fid = Some k | None -> false in
  let rec to_jump e =
    match e.d with
    | Call (g, _) -> jump g
    | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) | And (_, b) | Or (_, b) -> to_jump b
    | If (_, a, b) -> to_jump a || to_jump b
    | Cases l -> List.exists step l
    | _ -> false
  and step = function
    | Done e -> to_jump e
    | When (_, l) | Attempt (_, _, _, l) -> List.exists step l
    | Switch (_, arms, _) -> List.exists (fun (_, l) -> List.exists step l) arms
    | Bind _ -> false
  in
  let rec go e =
    let d d = { e with d; ef = None } in
    match e.d with
    | And (a, b) when to_jump b -> d (If (a, go b, mk B (Bool false)))
    | Or (a, b) when to_jump b -> d (If (a, mk B (Bool true), go b))
    | Let (v, a, b) -> d (Let (v, a, go b))
    | Seq (a, b) -> d (Seq (a, go b))
    | LetFun (l, b) -> d (LetFun (l, go b))
    | Try (a, x, b) -> d (Try (a, x, go b))
    | If (c, a, b) -> d (If (c, go a, go b))
    | Cases l -> d (Cases (List.map go_step l))
    | _ -> e
  and go_step = function
    | Done e -> Done (go e)
    | When (c, l) -> When (c, List.map go_step l)
    | Switch (e, arms, x) -> Switch (e, List.map (fun (ls, l) -> ls, List.map go_step l) arms, x)
    | Attempt (v, e, x, l) -> Attempt (v, e, x, List.map go_step l)
    | Bind _ as s -> s
  in
  if f.ret = B && to_jump f.body then f.body <- go f.body

let roots f =
  jumps f;
  f.loops <- tail_calls f f.body;
  Hashtbl.reset table;
  handlers := S.empty;
  marked := Hashtbl.create 5;
  let s = live f ~tail:true f.body S.empty in
  (* In a loop, what is needed at its start is needed all the way. *)
  if f.loops && f.feff.gc then
    S.iter (fun k -> let v = Hashtbl.find table k in if List.memq v f.free then Hashtbl.replace !marked k ()) s;
  f.rooted <- !marked
