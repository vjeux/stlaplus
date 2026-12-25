(* Writes random OCaml programs that test the translator.

     random_programs SEED FILES FUNCTIONS DEPTH DIR

   Nearly everything in these programs prints a number when it is computed, changes something, or can raise an exception. So a
   wrong order, or something left out, shows at once. DIR gets the files r1.ml, r2.ml and so on, `rlib.ml` that they use, and
   `random.ml` that runs all of them. Each file is a module: some types, exceptions, classes, functors and variables, FUNCTIONS
   functions, and calls of these. DEPTH says how deep expressions are. *)

let st = ref (Random.State.make [| 0 |])
let rnd n = Random.State.int !st n
let chance p = rnd 100 < p
let pick l = List.nth l (rnd (List.length l))
let spf = Printf.sprintf
let times n f = List.init n (fun _ -> f ())

let counter = ref 0
let fresh p = incr counter; spf "%s%d" p !counter

(* ---------------------------------------------------------------- types *)

type ty =
  | Int | Bool | Float | Str | Char | Unit | I32 | I64 | Nat
  | List of ty | Opt of ty | Arr of ty | Pair of ty * ty | Three of ty * ty * ty
  | Ref of ty | Fun of ty * ty | Lazy of ty
  | Rec of int | Sum of int | Var | Obj | Exn | Mod

type field = { f : string; t : ty; m : bool }
type con = { c : string; args : ty list; inline : field list }
type label = No | Lab of string | Optional of string
type fn = { n : string; ps : (label * ty) list; r : ty }

let records : field list list ref = ref []
let sums : con list list ref = ref []
let fns : fn list ref = ref []
let classes : string list ref = ref []  (* without parameters: only these can be inherited in the port *)
let made : string list ref = ref []  (* with one *)
let mods : string list ref = ref []
let functors : string list ref = ref []

let rec name = function
  | Int -> "int" | Bool -> "bool" | Float -> "float" | Str -> "string" | Char -> "char" | Unit -> "unit"
  | I32 -> "int32" | I64 -> "int64" | Nat -> "nativeint"
  | List t -> spf "%s list" (name t) | Opt t -> spf "%s option" (name t) | Arr t -> spf "%s array" (name t)
  | Pair (a, b) -> spf "(%s * %s)" (name a) (name b) | Three (a, b, c) -> spf "(%s * %s * %s)" (name a) (name b) (name c)
  | Ref t -> spf "%s ref" (name t) | Fun (a, b) -> spf "(%s -> %s)" (name a) (name b) | Lazy t -> spf "%s Lazy.t" (name t)
  | Rec i -> spf "t%d" i | Sum i -> spf "s%d" i | Var -> "Rlib.v" | Obj -> "Rlib.o" | Exn -> "exn" | Mod -> "(module Rlib.SIG)"

(** Whether `compare` and `Hashtbl.hash` can look at it. *)
let rec plain = function
  | Fun _ | Lazy _ | Obj | Exn | Mod -> false
  | List t | Opt t | Arr t | Ref t -> plain t
  | Pair (a, b) -> plain a && plain b
  | Three (a, b, c) -> plain a && plain b && plain c
  | Rec i -> List.for_all (fun f -> plain f.t) (List.nth !records i)
  | Sum i -> List.for_all (fun c -> List.for_all plain c.args && List.for_all (fun f -> plain f.t) c.inline) (List.nth !sums i)
  | _ -> true

let small () = pick [ Int; Int; Int; Int; Bool; Float; Float; Str; Char; I32; I64; Nat ]
let rec some_type d =
  if d <= 0 || chance 45 then small ()
  else
    let t () = some_type (d - 1) in
    match rnd 17 with
    | 0 | 1 -> List (t ()) | 2 -> Opt (t ()) | 3 -> Arr (t ()) | 4 -> Arr Float | 5 | 6 -> Pair (t (), t ()) | 7 -> Three (t (), t (), t ())
    | 8 -> Ref (t ()) | 9 | 10 -> Fun (t (), t ()) | 11 -> Lazy (t ())
    | 12 when !records <> [] -> Rec (rnd (List.length !records))
    | 13 when !sums <> [] -> Sum (rnd (List.length !sums))
    | 14 -> Var | 15 -> pick [ Obj; Exn; Mod ] | _ -> Unit
let rec plain_type d = let t = some_type d in if plain t then t else plain_type d

(** The function that turns a value into text. *)
let rec show = function
  | Int -> "Rlib.int" | Bool -> "Rlib.bool" | Float -> "Rlib.float" | Str -> "Rlib.str" | Char -> "Rlib.char" | Unit -> "Rlib.unit"
  | I32 -> "Rlib.Show.i32" | I64 -> "Rlib.Show.i64" | Nat -> "Rlib.Show.nat"
  | List t -> spf "(Rlib.list %s)" (show t) | Opt t -> spf "(Rlib.opt %s)" (show t) | Arr t -> spf "(Rlib.arr %s)" (show t)
  | Pair (a, b) -> spf "(Rlib.pair %s %s)" (show a) (show b) | Three (a, b, c) -> spf "(Rlib.three %s %s %s)" (show a) (show b) (show c)
  | Ref t -> spf "(Rlib.ref_ %s)" (show t) | Lazy t -> spf "(Rlib.lazy_ %s)" (show t)
  | Fun (Int, b) -> spf "(fun f -> Rlib.fn (%s (f 3)))" (show b)
  | Fun (Float, b) -> spf "(fun f -> Rlib.fn (%s (f 2.5)))" (show b)
  | Fun (Unit, b) -> spf "(fun f -> Rlib.fn (%s (f ())))" (show b)
  | Fun _ -> "(fun _ -> \"fun\")"
  | Rec i -> spf "show_t%d" i | Sum i -> spf "show_s%d" i | Var -> "Rlib.v" | Obj -> "Rlib.o" | Exn -> "Printexc.to_string" | Mod -> "Rlib.m"

(** What a `let rec` can define besides ordinary values. *)
type kind = Function | Behind  (** a function behind something that is computed first *) | Functions | Tuple | Reference | Node | Suspended | Module | Numbers | Own of ty

(** An int out of such a value, to be used where all of them are complete. [k] says how often functions go on. *)
let use (x, kind) k =
  match kind with
  | Function | Behind -> spf "(%s %s)" x k
  | Functions -> spf "((List.nth %s %d) %s)" x (rnd 4) k
  | Tuple -> spf "(fst %s + (snd %s) %s)" x x k
  | Reference -> spf "(!%s %s)" x k
  | Node -> spf "(match %s with Rlib.Node t -> t.v %s | Rlib.Leaf -> 0)" x k
  | Suspended -> spf "(Lazy.force %s)" x
  | Module -> spf "(let (module M : Rlib.SIG) = %s in M.f %s)" x k
  | Numbers -> spf "(Array.length %s + int_of_float %s.(0))" x x
  | Own Int -> x
  | Own t -> spf "(String.length (%s %s))" (show t) x

(** Those that are not circles have a type that everything else can use too. *)
let ordinary l =
  let f = Fun (Int, Int) in
  List.filter_map
    (fun (x, kind) ->
      match kind with
      | Function | Behind -> Some (x, f) | Tuple -> Some (x, Pair (Int, f)) | Reference -> Some (x, Ref f) | Suspended -> Some (x, Lazy Int)
      | Module -> Some (x, Mod) | Numbers -> Some (x, Arr Float) | Own t -> Some (x, t) | Functions | Node -> None)
    l

(* ---------------------------------------------------------------- expressions *)

(** The variables, the newest first. *)
type env = (string * ty) list
let add x t (env : env) = (x, t) :: List.remove_assoc x env
let adds l env = List.fold_left (fun e (x, t) -> add x t e) env l
let vars env t = List.filter_map (fun (x, u) -> if u = t then Some x else None) env
let new_var env =
  match List.filter (fun (x, _) -> not (String.contains x '.')) env with
  | l when l <> [] && chance 8 -> fst (pick l)
  | _ -> fresh "v"

let globals : env ref = ref []
let exceptions = [ "E0"; "E1"; "E2"; "Not_found"; "Exit"; "Failure"; "Invalid_argument" ]

let rec leaf (env : env) ty =
  let vs = vars env ty in
  if vs <> [] && chance 60 then pick vs
  else
    let l t = leaf env t in
    match ty with
    | Int -> (
        match rnd 14 with
        | 0 | 1 -> string_of_int (rnd 10)
        | 2 -> pick [ "max_int"; "min_int"; "(-1)"; "0"; "0x7fffffffffff"; "(1 lsl 61)" ]
        | 3 -> "!gi" | 4 -> spf "ga.(%d)" (rnd 3) | 5 -> "gr.x"
        | _ -> spf "(h %d)" (rnd 100))
    | Bool -> ( match rnd 6 with 0 -> "true" | 1 -> "false" | _ -> spf "(b %d)" (rnd 100))
    | Float -> ( match rnd 9 with 0 -> pick [ "0."; "(-0.)"; "1.5"; "nan"; "infinity"; "1e300"; "min_float"; "neg_infinity" ] | 1 -> "gr.y" | 2 -> spf "gf.(%d)" (rnd 2) | _ -> spf "(fl %d)" (rnd 100))
    | Str -> ( match rnd 7 with 0 -> pick [ "\"\""; "\"abc\""; "\"a\\000b\""; "\"12345678\"" ] | 1 -> "!gs" | _ -> spf "(s %d)" (rnd 100))
    | Char -> if chance 30 then pick [ "'a'"; "'\\000'"; "'z'" ] else spf "(c %d)" (rnd 100)
    | Unit -> ( match rnd 8 with 0 -> "()" | 1 -> "(gi := !gi + 1)" | 2 -> spf "(gi := %s)" (l Int) | 3 -> spf "(ga.(%d) <- %s)" (rnd 3) (l Int) | 4 -> spf "(gr.x <- %s)" (l Int) | _ -> spf "(say %d)" (rnd 100))
    | I32 -> spf "(i32 %d)" (rnd 100) | I64 -> spf "(i64 %d)" (rnd 100) | Nat -> spf "(nat %d)" (rnd 100)
    | List t -> if chance 40 then spf "([] : %s)" (name ty) else spf "[%s]" (String.concat "; " (times (1 + rnd 3) (fun () -> l t)))
    | Opt t -> if chance 40 then spf "(None : %s)" (name ty) else spf "(Some %s)" (l t)
    | Arr t -> spf "([|%s|] : %s)" (String.concat "; " (times (rnd 4) (fun () -> l t))) (name ty)
    | Pair (a, b) -> spf "(%s, %s)" (l a) (l b)
    | Three (a, b, c) -> spf "(%s, %s, %s)" (l a) (l b) (l c)
    | Ref t -> spf "(ref %s)" (l t)
    | Fun (a, b) -> let x = new_var env in spf "(fun (%s : %s) -> %s)" x (name a) (leaf (add x a env) b)
    | Lazy t -> spf "(lazy %s)" (l t)
    | Rec i -> spf "{ %s }" (String.concat "; " (List.map (fun f -> spf "%s = %s" f.f (l f.t)) (List.nth !records i)))
    | Sum i -> con l (pick (List.nth !sums i))
    | Var -> spf "(%s : Rlib.v)" (match rnd 4 with 0 -> "`A" | 1 -> spf "`B %s" (l Int) | 2 -> spf "`C (%s, %s)" (l Str) (l Float) | _ -> "`D")
    | Obj -> if !made <> [] && chance 40 then spf "(new %s %s)" (pick !made) (l Int) else spf "(new %s)" (pick ("Rlib.c0" :: !classes))
    | Exn -> ( match rnd 6 with 0 -> "E0" | 1 -> spf "(E1 %s)" (l Int) | 2 -> spf "(E2 (%s, %s))" (l Str) (l Int) | 3 -> "Not_found" | 4 -> spf "(Failure %s)" (l Str) | _ -> "Exit")
    | Mod -> if !mods <> [] && chance 50 then spf "(module %s : Rlib.SIG)" (pick !mods) else spf "(module struct let v = %s let f x = x + v end : Rlib.SIG)" (l Int)

and con l c =
  if c.inline <> [] then spf "(%s { %s })" c.c (String.concat "; " (List.map (fun f -> spf "%s = %s" f.f (l f.t)) c.inline))
  else match c.args with [] -> c.c | [ t ] -> spf "(%s %s)" c.c (l t) | ts -> spf "(%s (%s))" c.c (String.concat ", " (List.map l ts))

(** While it is true, patterns have no variables. *)
let closed = ref false

(** The translator refuses a lazy pattern in one of several cases, and a guard that changes something if a later case looks at what
    can change. So the first is only true outside of cases, the second only where no case has a guard. *)
let lazies = ref true
let changing = ref true

(** A pattern, and the variables that it binds. With [~all] it fits every value. *)
let rec pattern ~all env ty d : string * (string * ty) list =
  let p t = pattern ~all env t (d - 1) in
  let wild () = if !closed || chance 30 then "_", [] else let x = new_var env in x, [ x, ty ] in
  let several ts = let l = List.map p ts in let vs = List.concat_map snd l in if List.length (List.sort_uniq compare (List.map fst vs)) < List.length vs then List.map (fun _ -> "_") l, [] else List.map fst l, vs in
  if d <= 0 || chance 25 then wild ()
  else if (not all) && (not !closed) && chance 10 then (
    (* Alternatives. More than one of them can fit. *)
    closed := true;
    let l = List.init (2 + rnd 2) (fun _ -> fst (pattern ~all env ty d)) in
    closed := false;
    spf "(%s)" (String.concat " | " l), [])
  else if (not !closed) && chance 8 then (
    let q, vs = p ty in
    let x = fresh "v" in
    spf "(%s as %s)" q x, (x, ty) :: vs)
  else
    match ty with
    | Pair (Int, Int) when (not all) && (not !closed) && chance 30 -> let x = fresh "v" in spf "(%s, %d | %d, %s)" x (rnd 9) (rnd 9) x, [ x, Int ]
    | List t when (not all) && (not !closed) && chance 20 -> let x = fresh "v" in spf "([%s] | _ :: %s :: _)" x x, [ x, t ]
    | Pair (a, b) -> let l, vs = several [ a; b ] in spf "(%s)" (String.concat ", " l), vs
    | Three (a, b, c) -> let l, vs = several [ a; b; c ] in spf "(%s)" (String.concat ", " l), vs
    | Unit -> "()", []
    | Ref _ | Arr _ when not !changing -> wild ()
    | Ref t -> let q, vs = p t in spf "{ contents = %s }" q, vs
    (* The translator does not take a lazy pattern in one of several alternatives either. *)
    | Lazy _ when !closed || not !lazies -> wild ()
    | Lazy t -> let q, vs = p t in spf "(lazy %s)" q, vs
    | Rec i ->
        let fs = List.filter (fun f -> (!changing || not f.m) && chance 60) (List.nth !records i) in
        if fs = [] then wild () else let l, vs = several (List.map (fun f -> f.t) fs) in spf "{ %s; _ }" (String.concat "; " (List.map2 (fun f q -> spf "%s = %s" f.f q) fs l)), vs
    | _ when all -> wild ()
    | Int -> (if chance 20 then spf "(%d | %d | %d)" (rnd 9) (rnd 9) (rnd 99) else string_of_int (rnd 9)), []
    | Bool -> string_of_bool (chance 50), []
    | Float -> pick [ "0."; "1.5"; "3." ], []
    | Str -> pick [ "\"\""; "\"abc\""; "\"s1\""; "\"s2\""; "\"12345678\"" ], []
    | Char -> pick [ "'a'"; "('a' .. 'm')"; "('b' | 'z')" ], []
    | I32 -> spf "%dl" (rnd 9), [] | I64 -> spf "%dL" (rnd 9), [] | Nat -> spf "%dn" (rnd 9), []
    | List t -> ( match rnd 3 with 0 -> "[]", [] | 1 -> let l, vs = several [ t; ty ] in spf "(%s)" (String.concat " :: " l), vs | _ -> let l, vs = several [ t; t ] in spf "[%s]" (String.concat "; " l), vs)
    | Opt t -> if chance 40 then "None", [] else let q, vs = p t in spf "(Some %s)" q, vs
    | Arr t -> let l, vs = several (times (rnd 3) (fun () -> t)) in spf "[|%s|]" (String.concat "; " l), vs
    | Sum i -> (
        let c = pick (List.nth !sums i) in
        if c.inline <> [] && not (!changing || List.for_all (fun f -> not f.m) c.inline) then spf "(%s _)" c.c, []
        else if c.inline <> [] then let l, vs = several (List.map (fun f -> f.t) c.inline) in spf "(%s { %s })" c.c (String.concat "; " (List.map2 (fun f q -> spf "%s = %s" f.f q) c.inline l)), vs
        else match c.args with [] -> c.c, [] | [ t ] -> let q, vs = p t in spf "(%s %s)" c.c q, vs | ts -> if chance 20 then spf "(%s _)" c.c, [] else let l, vs = several ts in spf "(%s (%s))" c.c (String.concat ", " l), vs)
    | Var -> let q, vs = (match rnd 4 with 0 -> "`A", [] | 1 -> let q, vs = p Int in spf "`B %s" q, vs | 2 -> let l, vs = several [ Str; Float ] in spf "`C (%s)" (String.concat ", " l), vs | _ -> "`A | `D", []) in spf "(%s : Rlib.v)" q, vs
    | Exn -> exn_pattern env d
    | _ -> wild ()

and exn_pattern env d =
  let p t = pattern ~all:false env t (d - 1) in
  match pick exceptions with
  | "E1" -> let q, vs = p Int in spf "E1 %s" q, vs
  | "E2" -> let q, vs = p (Pair (Str, Int)) in if q.[0] = '(' && not (String.contains q '|') && not (Str.string_match (Str.regexp ".* as ") q 0) then spf "E2 %s" q, vs else "E2 _", []
  | ("Failure" | "Invalid_argument") as e -> let q, vs = p Str in spf "%s %s" e q, vs
  | e -> if chance 30 then "(E0 | Not_found | Division_by_zero)", [] else e, []

let rec exp (env : env) ty d : string =
  if d <= 0 then leaf env ty else match rnd 100 with n when n < 10 -> leaf env ty | n when n < 55 -> own env ty (d - 1 - rnd 2) | _ -> general env ty (d - 1 - rnd 2)

(** Anything, whose value is thrown away. *)
and any env d = if chance 60 then exp env Unit d else spf "ignore %s" (exp env (some_type 1) d)

(** [more]: these are not all cases. *)
and cases ?(more = false) env ty r d =
  let n = 1 + rnd 4 and last = chance 75 in
  let guards = List.init n (fun _ -> chance 20) in
  (* Guards that change nothing. *)
  let quiet = chance 40 in
  let one guarded =
    let before = !lazies, !changing in
    lazies := not (more || last || n > 1);
    changing := quiet || not (List.mem true guards);
    let p, vs = pattern ~all:false env ty 2 in
    lazies := fst before;
    changing := snd before;
    let e = adds vs env in
    let ints = List.filter_map (fun (x, t) -> if t = Int then Some x else None) e and bools = List.filter_map (fun (x, t) -> if t = Bool then Some x else None) e in
    let guard =
      if not guarded then ""
      else if not quiet then spf " when %s" (exp e Bool (d - 1))
      else if ints <> [] && chance 60 then spf " when %s > %d" (pick ints) (rnd 60)
      else if bools <> [] then spf " when %s" (pick bools)
      else spf " when %b" (chance 50)
    in
    spf "| %s%s -> %s" p guard (exp e r d)
  in
  String.concat " " (List.map one guards @ if last then [ spf "| %s -> %s" (if chance 50 then "_" else fresh "v") (exp env r d) ] else [])

and handlers env r d =
  let one () = let p, vs = exn_pattern env 2 in spf "| %s%s -> %s" p (if chance 15 then spf " when %s" (exp (adds vs env) Bool 1) else "") (exp (adds vs env) r d) in
  String.concat " " (times (1 + rnd 2) one @ if chance 30 then [ let x = fresh "v" in spf "| %s -> %s" x (exp (add x Exn env) r d) ] else [])

(** A call of a function that the file has. *)
and call env (f : fn) d =
  let arg t = exp env t (d - 1) in
  let given = List.mapi (fun i (l, t) -> i, match l with
    | No -> Some (arg t) | Lab n -> Some (spf "~%s:%s" n (arg t))
    | Optional n -> ( match rnd 4 with 0 -> None | 1 -> Some (spf "?%s:(%s)" n (if chance 50 then "None" else spf "Some %s" (arg t))) | _ -> Some (spf "~%s:%s" n (arg t)))) f.ps in
  let l = List.filter_map snd given in
  (* Arguments with labels can stand in any order. *)
  let l = if chance 30 then List.stable_sort (fun a b -> compare (a.[0] = '~') (b.[0] = '~')) l else l in
  if chance 12 && List.for_all (fun (l, _) -> l = No) f.ps && List.length l > 1 then
    let g = fresh "g" in
    let k = 1 + rnd (List.length l - 1) in
    spf "(let %s = %s %s in %s; %s %s)" g f.n (String.concat " " (List.filteri (fun i _ -> i < k) l)) (any env 1) g (String.concat " " (List.filteri (fun i _ -> i >= k) l))
  else if chance 10 && List.for_all (function Lab _, _ | No, _ -> true | _ -> false) f.ps && List.exists (function Lab _, _ -> true | _ -> false) f.ps && List.length l > 1 then
    (* One argument with a label later than the others. *)
    let g = fresh "g" in
    let late = List.find (fun a -> a.[0] = '~') l in
    spf "(let %s = %s %s in %s; %s %s)" g f.n (String.concat " " (List.filter (fun a -> a != late) l)) (any env 1) g late
  else spf "(%s %s)" f.n (String.concat " " l)

and general env ty d =
  let e = exp env ty in
  match rnd 37 with
  | 0 | 1 -> spf "(%s; %s)" (any env d) (e d)
  | 2 | 3 -> let t = some_type 2 in let x = new_var env in spf "(let %s = %s in %s)" x (exp env t d) (exp (add x t env) ty d)
  | 4 | 5 -> let t = some_type 2 in let p, vs = pattern ~all:(chance 70) env t 2 in spf "(let %s = %s in %s)" p (exp env t d) (exp (adds vs env) ty d)
  | 6 ->
      let a = some_type 1 and b = some_type 1 in
      let x = fresh "v" and y = fresh "v" in
      spf "(let %s = %s and %s = %s in %s)" x (exp env a d) y (exp env b d) (exp (add x a (add y b env)) ty d)
  | 7 | 8 -> spf "(if %s then %s else %s)" (exp env Bool d) (e d) (e d)
  | 9 | 10 -> let t = some_type 2 in spf "(match %s with %s)" (exp env t d) (cases env t ty d)
  | 11 ->
      let a = some_type 1 and b = some_type 1 in
      spf "(match %s, %s with %s)" (exp env a d) (exp env b d) (cases env (Pair (a, b)) ty d)
  | 12 ->
      let t = some_type 1 in
      spf "(match %s with exception %s -> %s %s)" (exp env t d) (let p, vs = exn_pattern env 1 in if vs = [] then p else "Not_found") (e d) (cases ~more:true env t ty d)
  | 13 | 14 -> spf "(try %s with %s)" (e d) (handlers env ty (d - 1))
  | 15 | 16 | 17 -> ( match List.filter (fun f -> f.r = ty) !fns with [] -> e d | l -> call env (pick l) d)
  | 18 ->
      let a = some_type 1 and b = some_type 1 in
      let x = fresh "v" in
      let p, vs = pattern ~all:true env b 2 in
      spf "((fun (%s : %s) %s -> %s) %s %s)" x (name a) p (exp (adds vs (add x a env)) ty d) (exp env a d) (exp env b d)
  | 19 ->
      let a = some_type 1 and b = some_type 1 in
      let f = fresh "f" and x = fresh "v" in
      let p, vs = pattern ~all:true env a 2 in
      let r = if chance 50 then ty else some_type 1 in
      spf "(let %s %s (%s : %s) = %s in %s)" f p x (name b) (exp (adds vs (add x b env)) r d) (exp (add f (Fun (a, Fun (b, r))) env) ty d)
  | 20 | 21 ->
      (* A loop: the function calls itself with a smaller number. *)
      let go = fresh "go" and n = fresh "n" and x = fresh "v" in
      let t = some_type 1 in
      let inner = add n Int (add x t env) in
      let again () = spf "(%s (%s - 1) %s)" go n (exp inner t (d - 1)) in
      let body = match rnd 4 with
        | 0 when ty = Bool -> spf "%s || %s" (exp inner Bool (d - 1)) (again ())
        | 1 when ty = Bool -> spf "%s && %s" (exp inner Bool (d - 1)) (again ())
        | 0 when ty = Int -> spf "%s + %s" (exp inner Int (d - 1)) (again ())
        | 1 when ty = Int -> spf "%s - %s" (again ()) (exp inner Int (d - 1))
        | 0 | 1 | 2 -> spf "(%s; %s)" (any inner (d - 1)) (again ())
        | _ -> spf "(if %s then %s else %s)" (exp inner Bool (d - 1)) (again ()) (if chance 50 then again () else exp inner ty (d - 1)) in
      spf "(let rec %s %s (%s : %s) = if %s <= 0 then %s else %s in %s (%s land 7) %s)" go n x (name t) n (exp inner ty (d - 1)) body go (exp env Int (d - 1)) (exp env t (d - 1))
  | 22 ->
      let ev = fresh "ev" and od = fresh "od" and n = fresh "n" in
      let inner = add n Int env in
      spf "(let rec %s %s = if %s <= 0 then %s else (%s; %s (%s - 1)) and %s %s = if %s <= 0 then %s else %s (%s - 1) in %s (%s land 7))" ev n n (exp inner ty (d - 1)) (any inner 1) od n od n n (exp inner ty (d - 1)) ev n (pick [ ev; od ])
        (exp env Int (d - 1))
  | 23 | 24 ->
      let t = some_type 1 in
      let r = fresh "r" in
      let inner = add r (Ref t) env in
      spf "(let %s = ref %s in %s; %s)" r (exp env t d) (any inner d) (exp inner ty d)
  | 25 -> spf "(raise %s)" (exp env Exn 1)
  | 26 -> let x = fresh "v" in spf "(match %s with %s when %s -> %s | _ -> failwith %s)" (exp env Bool d) x x (exp (add x Bool env) ty d) (exp env Str 1)
  | 27 ->
      let m = fresh "M" and t = some_type 1 in
      let x = fresh "x" in
      spf "(let module %s = struct %s let %s = %s let f (x : int) = %s end in %s)" m (if chance 50 then spf "let () = %s" (any env 1) else "") x (exp env t (d - 1)) (exp (add x t (add "x" Int env)) Int (d - 1))
        (exp (add (m ^ "." ^ x) t (add (m ^ ".f") (Fun (Int, Int)) env)) ty d)
  | 28 -> let m = fresh "M" in spf "(let (module %s : Rlib.SIG) = %s in %s)" m (exp env Mod d) (exp (add (m ^ ".v") Int (add (m ^ ".f") (Fun (Int, Int)) env)) ty d)
  | 29 ->
      let t = some_type 1 in
      let a = fresh "v" and x = fresh "v" in
      spf "(List.fold_left (fun (%s : %s) (%s : %s) -> %s) %s %s)" a (name ty) x (name t) (exp (add a ty (add x t env)) ty (d - 1)) (e d) (exp env (List t) d)
  | 30 -> spf "(let exception L of int in try %s with L x -> %s | E0 -> raise (L %s))" (spf "(if %s then raise (L %s)); %s" (exp env Bool 1) (exp env Int 1) (e d)) (exp (add "x" Int env) ty (d - 1)) (exp env Int 1)
  | 31 -> spf "(Fun.protect ~finally:(fun () -> %s) (fun () -> %s))" (exp env Unit (min d 1)) (e d)
  | 32 -> spf "(assert %s; %s)" (exp env Bool d) (e d)
  | 34 | 35 -> recursive env ty d
  | _ -> read env ty d

(** Values that refer to each other, and what is done with them. *)
and recursive env ty d =
  if chance 15 then begin
    (* An array of which nobody knows whether it has numbers with a fraction. *)
    let t = some_type 1 in
    let any = fresh "any" and v = fresh "v" and p = fresh "p" and q = fresh "q" and x = fresh "x" and f = fresh "f" and y = fresh "y" and l = fresh "l" in
    spf "(let %s (type any) (%s : any) (%s : any) : any array = let rec %s = (%s; [| %s; %s; %s |]) and %s = (fun () -> %s) and %s = %s and %s = [ %s ] in ignore (%s, %s); %s () in let %s = %s %s %s in %s)" any p q x
      (exp env Unit 1) p q p f x y (exp env (some_type 1) 1) l x y l f v any (exp env t (d - 1)) (exp env t (d - 1)) (exp (add v (Arr t) env) ty d)
  end
  else begin
    let defs, l = group env exp (d - 2) in
    let env = adds (ordinary l) env in
    let v = fresh "v" in
    if chance 25 then spf "(let rec %s in %s)" defs (exp env ty d)
    else spf "(let rec %s in let %s = %s in %s)" defs v (String.concat " + " (List.map (fun x -> use x "3") l)) (exp (add v Int env) ty d)
  end

(** The definitions of a `let rec` in which most are no functions, and what they are. OCaml first computes those whose size it does
    not know, whatever the source says, and then the others. What is not complete yet can stand in a block or in a function already.
    [now] makes what is computed at once. *)
and group env now d =
  let one i =
    ( fresh "x",
      if i = 0 then pick [ Function; Behind; Behind ]
      else pick [ Function; Behind; Behind; Behind; Functions; Functions; Tuple; Reference; Node; Suspended; Module; Numbers; Own (Rec 0); Own Int; Own (some_type 1); Own (some_type 2) ] )
  in
  let l = List.init (2 + rnd 4) one in
  let l = if chance 50 then List.rev l else l in
  let is k = List.filter_map (fun (x, kind) -> if List.mem kind k then Some x else None) l in
  let f () = pick (is [ Function; Behind ]) in
  let first s = if chance 50 then spf "(%s; %s)" (now env Unit d) s else s in
  let next k = use (pick l) k in
  let goes_on ?(more = "") env =
    let inner = add "k" Int env in
    spf "tick (); let k = k land 3 in if k = 0 then %s else %s + %s%s" (exp inner Int d) (next "(k - 1)") (if chance 50 then next "(k - 1)" else exp inner Int d) more
  in
  let define (x, kind) =
    let v = fresh "v" in
    match kind with
    | Function -> spf "%s k = %s" x (goes_on env)
    | Behind -> (
        let t = some_type 1 in
        spf "%s = %s" x
          (match rnd 6 with
          | 0 | 1 -> spf "(let %s = %s in fun k -> %s)" v (now env t d) (goes_on (add v t env))
          | 2 -> spf "(%s; fun k -> %s)" (now env Unit d) (goes_on env)
          | 3 -> spf "(let %s = [ %s; %s ] in %s; fun k -> %s)" v (f ()) (f ()) (now env Unit d) (goes_on ~more:(spf " + (List.nth %s 1) (k - 1)" v) env)
          | 4 -> spf "(let %s k = %s in %s; %s)" v (goes_on env) (now env Unit d) v
          | _ -> spf "(let module L = struct let %s = %s end in let exception X of int in fun k -> try if k = 7 then raise (X k); %s with X k -> k)" v (now env t d) (goes_on (add ("L." ^ v) t env))))
    | Functions ->
        let last () = pick ("[]" :: x :: is [ Functions ]) in
        spf "%s = %s" x (first (match rnd 3 with 0 -> spf "[ %s; %s ]" (f ()) (f ()) | 1 -> spf "%s :: %s" (f ()) (last ()) | _ -> spf "(let %s = %s in fun k -> k + %s) :: %s :: %s" v (now env Int d) v (f ()) (last ())))
    | Tuple -> spf "%s = %s" x (first (spf "(%s, %s)" (now env Int d) (f ())))
    | Reference -> spf "%s = %s" x (first (spf "ref %s" (f ())))
    | Node -> spf "%s = %s" x (first (spf "Rlib.Node { v = %s; next = %s }" (f ()) (pick ("Rlib.Leaf" :: is [ Node ]))))
    | Suspended -> spf "%s = lazy (%s + %s)" x (exp env Int d) (next "2")
    | Module -> spf "%s = (module struct let v = %s let f x = tick (); if x land 3 = 0 then v else %s end : Rlib.SIG)" x (now env Int d) (next "(x land 3 - 1)")
    | Numbers -> spf "%s = %s" x (first (spf "[| %s |]" (String.concat "; " (times (1 + rnd 3) (fun () -> now env Float d)))))
    | Own t -> spf "%s = %s" x (now env t d)
  in
  String.concat " and " (List.map define l), l

(** Takes a value out of something. *)
and read env ty d =
  let e t = exp env t d in
  let fields = List.concat (List.mapi (fun i fs -> List.filter_map (fun f -> if f.t = ty then Some (i, f.f) else None) fs) !records) in
  match rnd 13 with
  | 0 | 1 -> spf "!(%s)" (e (Ref ty))
  | 2 | 3 -> spf "%s.(%s land 3)" (e (Arr ty)) (e Int)
  | 4 -> spf "(fst %s)" (e (Pair (ty, small ())))
  | 5 -> spf "(snd %s)" (e (Pair (small (), ty)))
  | 6 -> spf "(Lazy.force %s)" (e (Lazy ty))
  | 7 -> spf "(List.hd %s)" (e (List ty))
  | 8 -> spf "(Option.get %s)" (e (Opt ty))
  | 9 -> let a = some_type 1 in spf "(%s %s)" (e (Fun (a, ty))) (e a)
  | 10 -> spf "(Rlib.get %s (%s land 1))" (e (Arr ty)) (e Int)
  | 11 -> spf "(Rlib.choose %s %s %s)" (e Bool) (e ty) (e ty)
  | _ -> if fields = [] then spf "(Rlib.id %s)" (e ty) else let i, f = pick fields in spf "%s.%s" (e (Rec i)) f

(** What only this type has. *)
and own env ty d =
  let e t = exp env t d in
  let fn ?(n = 1) a r = let x = new_var env in ignore n; spf "(fun (%s : %s) -> %s)" x (name a) (exp (add x a env) r (d - 1)) in
  match ty with
  | Int -> (
      match rnd 32 with
      | 24 -> spf "(%s %s %s)" (e Int) (pick [ "lsl"; "lsr"; "asr" ]) (spf "(Sys.opaque_identity %s)" (if chance 50 then e Int else pick [ "63"; "64"; "65"; "(-1)"; "127" ]))
      | 25 -> spf "(%s %s (-1))" (if chance 50 then "min_int" else e Int) (pick [ "/"; "mod" ])
      | 26 -> let t = some_type 1 in let x = fresh "v" and a = fresh "v" in spf "(List.fold_right (fun (%s : %s) (%s : int) -> %s) %s %s)" x (name t) a (exp (add x t (add a Int env)) Int (d - 1)) (e (List t)) (e Int)
      | 27 -> let t = some_type 1 in spf "(Option.fold ~none:%s ~some:%s %s)" (e Int) (fn t Int) (e (Opt t))
      | 28 -> let k = fresh "v" and x = fresh "v" and a = fresh "v" in spf "(Rlib.M.fold (fun %s (%s : int) %s -> %s) (Rlib.M.%s) %s)" k x a (exp (add k Int (add x Int (add a Int env))) Int (d - 1)) (match rnd 3 with 0 -> spf "add %s %s (Rlib.map %s)" (e Int) (e Int) (e (List Int)) | 1 -> spf "remove %s (Rlib.map %s)" (e Int) (e (List Int)) | _ -> spf "union (fun _ a b -> say %d; Some (a - b)) (Rlib.map %s) (Rlib.map %s)" (rnd 100) (e (List Int)) (e (List Int))) (e Int)
      | 29 -> let t = some_type 1 in let x = fresh "v" and a = fresh "v" in spf "(Array.fold_left (fun (%s : int) (%s : %s) -> %s) %s %s)" a x (name t) (exp (add x t (add a Int env)) Int (d - 1)) (e Int) (e (Arr t))
      | 30 -> spf "(Bytes.get_uint16_%s (Bytes.of_string %s) (%s land 7))" (pick [ "le"; "be" ]) (e Str) (e Int)
      | 31 -> spf "(String.index %s %s)" (e Str) (e Char)
      | 0 | 1 | 2 -> spf "(%s + %s)" (e Int) (e Int) | 3 | 4 -> spf "(%s - %s)" (e Int) (e Int) | 5 -> spf "(%s * %s)" (e Int) (e Int)
      | 6 -> spf "(%s / %s)" (e Int) (e Int) | 7 -> spf "(%s mod %s)" (e Int) (e Int)
      | 8 -> spf "(%s %s %s)" (e Int) (pick [ "land"; "lor"; "lxor" ]) (e Int)
      | 9 -> spf "(%s %s (Sys.opaque_identity (%s land 63)))" (e Int) (pick [ "lsl"; "lsr"; "asr" ]) (e Int)
      | 10 -> spf "(%s %s)" (pick [ "succ"; "pred"; "abs"; "lnot"; "-"; "Fun.id" ]) (e Int)
      | 11 -> let t = plain_type 2 in spf "(compare %s %s)" (e t) (e t)
      | 12 -> spf "(%s %s %s)" (pick [ "min"; "max" ]) (e Int) (e Int)
      | 13 -> spf "(String.length %s)" (e Str) | 14 -> spf "(List.length %s)" (e (List (some_type 1))) | 15 -> spf "(Array.length %s)" (e (Arr (some_type 1)))
      | 16 -> spf "(Char.code %s)" (e Char) | 17 -> spf "(int_of_float %s)" (e Float)
      | 18 -> spf "(%s)" (match rnd 3 with 0 -> "Int32.to_int " ^ e I32 | 1 -> "Int64.to_int " ^ e I64 | _ -> "Nativeint.to_int " ^ e Nat)
      | 19 -> spf "(Hashtbl.hash %s)" (e (plain_type 2))
      | 20 -> spf "(%s)#get" (e Obj) | 21 -> spf "((%s)#add %s)" (e Obj) (e Int)
      | 22 -> spf "(int_of_string (string_of_int %s))" (e Int)
      | _ -> spf "(- %s)" (e Int))
  | Bool -> (
      match rnd 12 with
      | 0 | 1 | 2 -> let t = if chance 50 then small () else plain_type 2 in spf "(%s %s %s)" (e t) (pick [ "="; "<>"; "<"; "<="; ">"; ">=" ]) (e t)
      | 3 -> spf "(%s %s %s)" (e Int) (pick [ "=="; "!=" ]) (e Int)
      | 4 | 5 -> spf "(%s && %s)" (e Bool) (e Bool) | 6 | 7 -> spf "(%s || %s)" (e Bool) (e Bool)
      | 8 -> spf "(not %s)" (e Bool)
      | 9 -> let t = plain_type 1 in spf "(List.mem %s %s)" (e t) (e (List t))
      | 10 -> let t = some_type 1 in spf "(%s %s %s)" (pick [ "List.exists"; "List.for_all" ]) (fn t Bool) (e (List t))
      | _ -> spf "(%s = %s)" (e Int) (e Int))
  | Float -> (
      match rnd 12 with
      | 0 | 1 -> spf "(%s +. %s)" (e Float) (e Float) | 2 -> spf "(%s -. %s)" (e Float) (e Float) | 3 | 4 -> spf "(%s *. %s)" (e Float) (e Float) | 5 -> spf "(%s /. %s)" (e Float) (e Float)
      | 6 -> spf "(%s %s)" (pick [ "sqrt"; "floor"; "ceil"; "abs_float"; "-." ]) (e Float)
      | 7 -> spf "(float_of_int %s)" (e Int) | 8 | 9 -> spf "(%s %s %s)" (pick [ "min"; "max" ]) (e Float) (e Float)
      | 10 -> spf "(float_of_string (string_of_float (Rlib.no_sign %s)))" (e Float)
      | _ -> spf "(%s)" (match rnd 3 with 0 -> "Int64.to_float " ^ e I64 | 1 -> "Int64.float_of_bits " ^ e I64 | _ -> "Nativeint.to_float " ^ e Nat))
  | Str -> (
      match rnd 16 with
      | 11 -> spf "(String.map %s %s)" (fn Char Char) (e Str)
      | 12 -> let b = fresh "b" in spf "(let %s = Buffer.create 3 in Buffer.add_string %s %s; Buffer.add_char %s %s; Buffer.add_substring %s %s (%s land 3) (%s land 3); Buffer.contents %s)" b b (e Str) b (e Char) b (e Str) (e Int) (e Int) b
      | 13 -> let b = fresh "b" in spf "(let %s = Bytes.of_string %s in Bytes.set %s (%s land 3) %s; Bytes.fill %s (%s land 1) (%s land 1) %s; Bytes.to_string %s)" b (e Str) b (e Int) (e Char) b (e Int) (e Int) (e Char) b
      | 14 -> spf "(match %s with \"abc\" -> %s | \"s1\" | \"s2\" -> %s | \"\" -> %s | \"s7\" when %s -> %s | other -> other ^ %s)" (e Str) (e Str) (e Str) (e Str) (e Bool) (e Str) (e Str)
      | 15 -> spf "(String.%s %s)" (pick [ "trim"; "escaped"; "uppercase_ascii"; "capitalize_ascii" ]) (e Str)
      | 0 | 1 | 2 -> spf "(%s ^ %s)" (e Str) (e Str) | 3 -> spf "(string_of_int %s)" (e Int) | 4 -> let t = some_type 1 in spf "(%s %s)" (show t) (e t)
      | 5 -> spf "(String.sub %s (%s land 3) (%s land 3))" (e Str) (e Int) (e Int) | 6 -> spf "(String.make (%s land 7) %s)" (e Int) (e Char)
      | 7 -> spf "(String.concat %s %s)" (e Str) (e (List Str)) | 8 -> spf "(Printf.sprintf \"%%d %%s %%c|%%5.2f|%%B %%x\" %s %s %s %s %s %s)" (e Int) (e Str) (e Char) (spf "(Rlib.no_sign %s)" (e Float)) (e Bool) (e Int)
      | 9 -> spf "(%s)#text" (e Obj) | _ -> spf "(string_of_float (Rlib.no_sign %s))" (e Float))
  | Char -> ( match rnd 3 with 0 -> spf "(Char.chr (%s land 127))" (e Int) | 1 -> spf "%s.[%s land 3]" (e Str) (e Int) | _ -> spf "(Char.uppercase_ascii %s)" (e Char))
  | Unit -> (
      match rnd 21 with
      | 0 | 1 -> let t = some_type 1 in ( match vars env (Ref t) with [] -> spf "(gi := %s)" (e Int) | l -> spf "(%s := %s)" (pick l) (e t))
      | 2 -> ( match List.filter_map (fun (x, t) -> match t with Ref t -> Some (x, t) | _ -> None) env with [] -> spf "(gi := %s)" (e Int) | l -> let x, t = pick l in spf "(%s := %s)" x (e t))
      | 3 -> spf "(ga.(%s land 3) <- %s)" (e Int) (e Int) | 4 -> spf "(gf.(%s land 1) <- %s)" (e Int) (e Float) | 5 -> spf "(gr.%s)" (match rnd 3 with 0 -> spf "x <- %s" (e Int) | 1 -> spf "y <- %s" (e Float) | _ -> spf "z <- %s" (e Str))
      | 6 -> let t = some_type 1 in spf "(%s.(%s land 1) <- %s)" (e (Arr t)) (e Int) (e t)
      | 7 -> (
          match List.concat (List.mapi (fun i fs -> List.filter_map (fun f -> if f.m then Some (i, f) else None) fs) !records) with
          | [] -> e Unit | l -> let i, f = pick l in spf "(%s.%s <- %s)" (e (Rec i)) f.f (e f.t))
      | 8 | 9 -> let i = fresh "i" in spf "(for %s = %s land 7 %s %s land 7 do %s done)" i (e Int) (pick [ "to"; "to"; "downto" ]) (e Int) (exp (add i Int env) Unit (d - 1))
      | 10 | 11 -> let r = fresh "k" in spf "(let %s = ref (%s land 7) in while decr %s; !%s > 0 && %s do %s done)" r (e Int) r r (e Bool) (exp (add r Int env |> List.remove_assoc r) Unit (d - 1))
      | 12 -> spf "(if %s then %s)" (e Bool) (e Unit) | 13 -> spf "(%s; %s)" (e Unit) (e Unit)
      | 14 -> let t = some_type 1 in spf "(%s %s %s)" "List.iter" (fn t Unit) (e (List t))
      | 15 -> let t = some_type 1 in spf "(Array.iteri (fun _ -> %s) %s)" (fn t Unit) (e (Arr t))
      | 16 -> spf "((%s)#set %s)" (e Obj) (e Int) | 17 -> spf "(ignore %s)" (e (some_type 2)) | 18 -> spf "(gs := %s)" (e Str)
      | 19 -> spf "(%s gi)" (pick [ "incr"; "decr" ]) | _ -> spf "(Hashtbl.replace gt (%s land 7) %s)" (e Int) (e Int))
  | I32 | I64 | Nat -> (
      let m = match ty with I32 -> "Int32" | I64 -> "Int64" | _ -> "Nativeint" in
      match rnd 9 with
      | 0 | 1 -> spf "(%s.%s %s %s)" m (pick [ "add"; "sub"; "mul"; "logand"; "logor"; "logxor"; "min"; "max" ]) (e ty) (e ty)
      | 2 -> spf "(%s.%s %s %s)" m (pick [ "div"; "rem" ]) (e ty) (e ty) | 3 -> spf "(%s.%s %s (%s land %d))" m (pick [ "shift_left"; "shift_right"; "shift_right_logical" ]) (e ty) (e Int) (pick [ 31; 31; 63 ])
      | 4 -> spf "(%s.%s %s)" m (pick [ "neg"; "succ"; "pred"; "abs"; "lognot" ]) (e ty) | 5 -> spf "(%s.of_string (%s.to_string %s))" m m (e ty)
      | 6 -> spf "%s.%s" m (pick [ "max_int"; "min_int"; "minus_one"; "zero" ])
      | 7 when ty = I64 -> spf "(Int64.%s)" (match rnd 3 with 0 -> "of_int32 " ^ e I32 | 1 -> spf "bits_of_float (Rlib.no_sign %s)" (e Float) | _ -> "of_nativeint " ^ e Nat)
      | _ -> spf "(%s.of_int %s)" m (e Int))
  | List t -> (
      match rnd 16 with
      | 9 -> let a = some_type 1 in let i = fresh "i" and x = fresh "v" in spf "(List.mapi (fun %s (%s : %s) -> %s) %s)" i x (name a) (exp (add i Int (add x a env)) t (d - 1)) (e (List a))
      | 10 -> let a = some_type 1 and b = some_type 1 in let x = fresh "v" and y = fresh "v" in spf "(List.map2 (fun (%s : %s) (%s : %s) -> %s) %s %s)" x (name a) y (name b) (exp (add x a (add y b env)) t (d - 1)) (e (List a)) (e (List b))
      | 11 -> let a = some_type 1 in spf "(List.concat_map %s %s)" (fn a ty) (e (List a))
      | 12 when plain t -> let x = fresh "v" and y = fresh "v" in spf "(List.%s (fun (%s : %s) (%s : %s) -> %s; compare %s %s) %s)" (pick [ "sort"; "stable_sort"; "sort_uniq" ]) x (name t) y (name t) (any (add x t (add y t env)) 1) x y (e ty)
      | 13 -> let a = some_type 1 in spf "(List.rev_map %s %s)" (fn a t) (e (List a))
      | 14 -> spf "(fst (List.partition %s %s))" (fn t Bool) (e ty)
      | 15 -> let a = small () in spf "(fst (List.split %s))" (e (List (Pair (t, a))))
      | 0 | 1 -> spf "(%s :: %s)" (e t) (e ty) | 2 -> spf "(%s @ %s)" (e ty) (e ty) | 3 -> let a = some_type 1 in spf "(List.map %s %s)" (fn a t) (e (List a))
      | 4 -> spf "(List.rev %s)" (e ty) | 5 -> spf "(List.filter %s %s)" (fn t Bool) (e ty) | 6 -> spf "(List.init (%s land 3) %s)" (e Int) (fn Int t)
      | 7 when plain t -> spf "(List.sort compare %s)" (e ty) | _ -> spf "[%s]" (String.concat "; " (times (1 + rnd 3) (fun () -> e t))))
  | Opt t -> ( match rnd 4 with 0 -> spf "(List.find_opt %s %s)" (fn t Bool) (e (List t)) | 1 -> let a = some_type 1 in spf "(Option.map %s %s)" (fn a t) (e (Opt a)) | _ -> spf "(Some %s)" (e t))
  | Arr t -> (
      match rnd 7 with
      | 0 -> spf "(Array.make (%s land 3) %s)" (e Int) (e t) | 1 -> spf "(Array.init (%s land 3) %s)" (e Int) (fn Int t) | 2 -> let a = some_type 1 in spf "(Array.map %s %s)" (fn a t) (e (Arr a))
      | 3 -> spf "(Array.append %s %s)" (e ty) (e ty) | 4 -> spf "(Array.sub %s (%s land 1) (%s land 1))" (e ty) (e Int) (e Int) | 5 -> spf "(Array.of_list %s)" (e (List t))
      | _ -> spf "([|%s|] : %s)" (String.concat "; " (times (1 + rnd 3) (fun () -> e t))) (name ty))
  | Pair (a, b) -> if a = b && chance 20 then spf "(Rlib.swap %s)" (e ty) else spf "(%s, %s)" (e a) (e b)
  | Three (a, b, c) -> spf "(%s, %s, %s)" (e a) (e b) (e c)
  | Ref t -> spf "(ref %s)" (e t)
  | Fun (a, b) -> (
      match rnd 4 with
      | 0 -> spf "(function %s)" (cases env a b (d - 1))
      | 1 -> ( match List.filter (fun f -> match f.ps with [ (No, _); (No, y) ] -> y = a && f.r = b | _ -> false) !fns with [] -> fn a b | l -> let f = pick l in spf "(%s %s)" f.n (e (snd (List.hd f.ps))))
      | 2 -> spf "(%s; %s)" (any env 1) (fn a b)
      | _ -> fn a b)
  | Lazy t -> if chance 20 then spf "(Lazy.from_val %s)" (e t) else spf "(lazy %s)" (e t)
  | Rec i ->
      let fs = List.nth !records i in
      let set f = spf "%s = %s" f.f (e f.t) in
      let some = List.filter (fun _ -> chance 40) fs in
      if some <> [] && List.length some < List.length fs && chance 60 then spf "{ %s with %s }" (e ty) (String.concat "; " (List.map set some))
      else
        let fs = if chance 50 then List.rev fs else fs in
        spf "{ %s }" (String.concat "; " (List.map set fs))
  | Sum i -> con e (pick (List.nth !sums i))
  | Var -> spf "(%s : Rlib.v)" (match rnd 3 with 0 -> spf "`B %s" (e Int) | 1 -> spf "`C (%s, %s)" (e Str) (e Float) | _ -> spf "if %s then `A else `D" (e Bool))
  | Obj ->
      if !made <> [] && chance 40 then spf "(new %s %s)" (pick !made) (e Int)
      else if chance 40 then spf "(new %s)" (pick ("Rlib.c0" :: !classes))
      else
        let x = fresh "v" in
        spf "(object (self) inherit %s as super method! add %s = %s end)" (pick ("Rlib.c0" :: !classes)) x
          (match rnd 3 with 0 -> spf "(super#add %s)" (exp (add x Int env) Int (d - 1)) | 1 -> spf "(self#get + %s)" (exp (add x Int env) Int (d - 1)) | _ -> exp (add x Int env) Int (d - 1))
  | Exn -> ( match rnd 4 with 0 -> spf "(E1 %s)" (e Int) | 1 -> spf "(E2 (%s, %s))" (e Str) (e Int) | 2 -> spf "(Failure %s)" (e Str) | _ -> spf "(Invalid_argument %s)" (e Str))
  | Mod ->
      if chance 30 && !functors <> [] then spf "(module %s (struct let v = %s let f x = %s end) : Rlib.SIG)" (pick !functors) (e Int) (exp (add "x" Int env) Int (d - 1))
      else spf "(module struct let v = %s let f x = %s end : Rlib.SIG)" (e Int) (exp (add "x" Int env) Int (d - 1))

(* ---------------------------------------------------------------- files *)

let file i functions depth =
  let b = Buffer.create 100000 in
  let line fmt = Printf.ksprintf (fun s -> Buffer.add_string b s; Buffer.add_char b '\n') fmt in
  records := []; sums := []; fns := []; classes := []; made := []; mods := []; functors := []; globals := [];
  counter := 0;
  line "open Rlib";
  line "exception E0 exception E1 of int exception E2 of string * int";
  line "type global = { mutable x : int; mutable y : float; mutable z : string }";
  let fields prefix = List.mapi (fun k t -> { f = spf "%s%c" prefix (Char.chr (97 + k)); t; m = chance 40 }) in
  let typ f = spf "%s%s : %s" (if f.m then "mutable " else "") f.f (name f.t) in
  for k = 0 to 2 do
    let ts = if k = 0 then [ Float; Float; Float ] else times (1 + rnd 4) (fun () -> some_type 1) in
    let fs = fields (spf "t%d" k) ts in
    records := !records @ [ fs ];
    line "type t%d = { %s }" k (String.concat "; " (List.map typ fs));
    line "let show_t%d t = \"{\" ^ %s ^ \"}\"" k (String.concat " ^ \";\" ^ " (List.map (fun f -> spf "%s t.%s" (show f.t) f.f) fs))
  done;
  for k = 0 to 1 do
    let cs = List.init (1 + rnd 5) (fun j ->
      let c = spf "S%d%c" k (Char.chr (65 + j)) in
      if j > 0 && chance 25 then { c; args = []; inline = fields (spf "s%d%c" k (Char.chr (97 + j))) (times (1 + rnd 3) (fun () -> some_type 1)) }
      else { c; args = times (if j = 0 then 0 else rnd 4) (fun () -> some_type 1); inline = [] }) in
    sums := !sums @ [ cs ];
    line "type s%d = %s" k (String.concat " | " (List.map (fun c ->
      if c.inline <> [] then spf "%s of { %s }" c.c (String.concat "; " (List.map typ c.inline)) else if c.args = [] then c.c else spf "%s of %s" c.c (String.concat " * " (List.map name c.args))) cs));
    line "let show_s%d = function %s" k (String.concat " | " (List.map (fun c ->
      if c.inline <> [] then spf "%s t -> \"%s{\" ^ %s" c.c c.c (String.concat " ^ \";\" ^ " (List.map (fun f -> spf "%s t.%s" (show f.t) f.f) c.inline))
      else if c.args = [] then spf "%s -> \"%s\"" c.c c.c
      else let xs = List.mapi (fun i t -> spf "x%d" i, t) c.args in spf "%s (%s) -> \"%s(\" ^ %s" c.c (String.concat ", " (List.map fst xs)) c.c (String.concat " ^ \",\" ^ " (List.map (fun (x, t) -> spf "%s %s" (show t) x) xs))) cs))
  done;
  line "let gi = ref (h 1)\nlet ga = [| h 2; h 3; h 4 |]\nlet gf = [| fl 1; fl 2 |]\nlet gs = ref (s 5)\nlet gr = { x = h 6; y = fl 7; z = s 8 }\nlet gt : (int, int) Hashtbl.t = Hashtbl.create 3";
  line "let reset () = gi := 1; ga.(0) <- 2; ga.(1) <- 3; ga.(2) <- 4; gf.(0) <- 1.; gf.(1) <- 2.; gs := \"s5\"; gr.x <- 6; gr.y <- 7.; gr.z <- \"s8\"; Hashtbl.reset gt";
  let guarded_in env t d = spf "(try fuel := 3000; %s with e -> fuel := 3000; say 1; print (Printexc.to_string e); %s)" (exp env t d) (leaf [] t) in
  let guarded t d = guarded_in !globals t d in
  let recursive () = if chance 50 then "", "0" else let defs, l = group !globals guarded_in 1 in spf "let rec %s" defs, spf "(try %s with _ -> 0)" (String.concat " + " (List.map (fun x -> use x "2") l)) in
  let nth = ref 0 in
  let tests = ref [] in
  for k = 1 to functions do
    (* Now and then something else than a function: these are computed when the program starts. *)
    (match rnd 15 with
    | 12 | 13 | 14 ->
        let defs, l = group !globals guarded_in 2 in
        line "let rec %s" defs;
        globals := adds (ordinary l) !globals;
        List.iter (fun x -> tests := spf "string_of_int %s" (use x "3") :: !tests) l
    | 0 | 1 -> let t = some_type 2 in let x = fresh "g" in line "let %s : %s = %s" x (name t) (guarded t depth); globals := add x t !globals; tests := spf "%s %s" (show t) x :: !tests
    | 2 -> let t = plain_type 2 in let p, vs = pattern ~all:true [] t 3 in line "let %s = %s" p (guarded t depth); globals := adds vs !globals; List.iter (fun (x, t) -> tests := spf "%s %s" (show t) x :: !tests) vs
    | 3 -> line "let _ = %s" (guarded (some_type 2) depth)
    | 4 when List.length !classes < 3 ->
        let c = fresh "c" in
        let with_ = chance 40 in
        let env = if with_ then add "a" Int !globals else !globals in
        let guarded t d = spf "(try %s with _ -> %s)" (exp env t d) (leaf [] t) in
        line "class %s%s = object (self) inherit %s as super val mutable w = %s val %s = %s method! set x = w <- %s; super#set (w + x) method! get = %s method! text = %s end" c (if with_ then " (a : int)" else "") (pick ("Rlib.c0" :: !classes)) (guarded Int 2) (fresh "u") (guarded (plain_type 1) 2)
          (exp (add "x" Int (add "w" Int env)) Int 2) (exp (add "w" Int env) Int 2) (if chance 50 then "super#text ^ string_of_int self#get" else exp (add "w" Int env) Str 2);
        if with_ then made := c :: !made else classes := c :: !classes
    | 5 ->
        let m = fresh "A" in
        let more, v = recursive () in
        line "module %s = struct let () = say %d %s let v = %s + %s let f x = %s end" m (rnd 100) more (guarded Int 2) v (exp (add "x" Int (add "v" Int !globals)) Int depth);
        mods := m :: !mods; globals := add (m ^ ".v") Int (add (m ^ ".f") (Fun (Int, Int)) !globals)
    | 6 ->
        let m = fresh "F" in
        let more, v = recursive () in
        line "module %s (X : SIG) = struct let () = say %d %s let v = %s + %s let f x = %s end" m (rnd 100) more (guarded Int 2) v (exp (add "x" Int (add "v" Int (add "X.v" Int (add "X.f" (Fun (Int, Int)) !globals)))) Int depth);
        functors := m :: !functors;
        if !mods <> [] then begin
          let a = fresh "A" in
          line "module %s = %s (%s)" a m (pick !mods);
          mods := a :: !mods; globals := add (a ^ ".v") Int (add (a ^ ".f") (Fun (Int, Int)) !globals)
        end
    | _ -> ());
    ignore k;
    let f = fresh "f" in
    let r = some_type 2 in
    let ps = times (1 + rnd 3) (fun () -> (if chance 15 then Lab (fresh "l") else if chance 10 then Optional (fresh "o") else No), some_type 2) in
    (* What is optional must not come last. *)
    let ps = match List.rev ps with (Optional _, t) :: rest -> List.rev ((No, t) :: rest) | (Lab _, _) :: _ when List.exists (function Optional _, _ -> true | _ -> false) ps -> ps @ [ No, Int ] | _ -> ps in
    let env = ref !globals in
    let head = List.map (fun (l, t) ->
      match l with
      | No when chance 25 -> let p, vs = pattern ~all:true [] t 2 in env := adds vs !env; spf "(%s : %s)" p (name t)
      | No -> let x = fresh "a" in env := add x t !env; spf "(%s : %s)" x (name t)
      | Lab n -> env := add n t !env; spf "~(%s : %s)" n (name t)
      | Optional n -> let d = leaf !env t in env := add n t !env; spf "?(%s = (%s : %s))" n d (name t)) ps in
    let me = { n = f; ps; r } in
    if chance 25 then begin
      (* It calls itself: a number says how often. *)
      let n = fresh "n" in
      let inner = add n Int !env in
      let again () = spf "(%s (%s - 1) %s)" f n (String.concat " " (List.filter_map (fun (l, t) -> match l with No -> Some (exp inner t 1) | Lab x -> Some (spf "~%s:%s" x (exp inner t 1)) | Optional x -> if chance 50 then None else Some (spf "~%s:%s" x (exp inner t 1))) ps)) in
      line "let rec %s %s %s : %s = tick (); if %s <= 0 then %s else %s" f n (String.concat " " head) (name r) n (exp !env r (depth - 2)) (if chance 50 then spf "(%s; %s)" (any inner (depth - 2)) (again ()) else spf "(if %s then %s else %s)" (exp inner Bool (depth - 2)) (again ()) (again ()));
      fns := { me with n = spf "%s (h %d land 3)" f (rnd 100) } :: !fns
    end
    else begin
      line "let %s %s : %s =%s %s" f (String.concat " " head) (name r) (if chance 70 then " tick ();" else "") (exp !env r depth);
      fns := me :: !fns
    end;
    for _ = 1 to 2 do
      incr nth;
      line "let () = test \"r%d.%s\" reset (fun () -> %s %s)" i f (show r) (call !globals { (List.hd !fns) with ps } 2)
    done
  done;
  List.iteri (fun k t -> line "let () = test \"r%d.g%d\" reset (fun () -> %s)" i k t) (List.rev !tests);
  Buffer.contents b

let library = {|(* What the random programs use. *)
exception Stop
let fuel = ref 3000
let out = Buffer.create 10000
let more = ref 0
let print s = if Buffer.length out < 3000 then (Buffer.add_string out s; Buffer.add_char out ' ') else more := Hashtbl.hash (!more, s)
let tick () = decr fuel; if !fuel < 0 then raise Stop
let say n = tick (); print (string_of_int n)
let h n = say n; n
let b n = say n; n land 1 = 0
let fl n = say n; float_of_int n /. 4.
let s n = say n; "s" ^ string_of_int (n land 7)
let c n = say n; Char.chr (97 + (n mod 26))
let i32 n = say n; Int32.of_int (n - 50)
let i64 n = say n; Int64.of_int (n - 50)
let nat n = say n; Nativeint.of_int (n - 50)
let id x = x
let swap (a, b) = b, a
let get a i = a.(i)
let choose b x y = if b then x else y
let int = string_of_int
let bool = string_of_bool
(* What sign a NaN has after an operation depends on the instruction that a compiler takes for it. *)
let no_sign x = if x <> x then nan else x
let float x = if x <> x then "nan" else Printf.sprintf "%h" x
let str s = Printf.sprintf "%S" s
let char c = Printf.sprintf "%C" c
let unit () = "()"

let show_list a b f l = a ^ String.concat ";" (List.map f l) ^ b
module Show = struct
  let i32 = Int32.to_string let i64 = Int64.to_string let nat = Nativeint.to_string
end
let list f l = show_list "[" "]" f l
let arr f a = show_list "[|" "|]" f (Array.to_list a)
let opt f = function None -> "None" | Some x -> "Some " ^ f x
let pair f g (a, b) = "(" ^ f a ^ "," ^ g b ^ ")"
let three f g h (a, b, c) = "(" ^ f a ^ "," ^ g b ^ "," ^ h c ^ ")"
let ref_ f r = "ref " ^ f !r
let lazy_ f l = "lazy " ^ f (Lazy.force l)
let fn s = "fun:" ^ s
type v = [ `A | `B of int | `C of string * float | `D ]
let v : v -> string = function `A -> "A" | `B n -> "B" ^ int n | `C (s, f) -> "C" ^ str s ^ float f | `D -> "D"
type o = < get : int; set : int -> unit; add : int -> int; text : string >
let o (x : o) = Printf.sprintf "<%d %s>" x#get x#text
class c0 = object (self) val mutable n = h 77 method get = n method set (x : int) = say x; n <- x method add (x : int) : int = say x; n <- n + x; self#get method text = "o" ^ string_of_int self#get end
module type SIG = sig val v : int val f : int -> int end
type 'a node = Leaf | Node of { v : 'a; mutable next : 'a node }
let m (module M : SIG) = Printf.sprintf "M(%d)" M.v
module M = Map.Make (struct type t = int let compare (a : int) b = print "c"; compare a b end)
let map l = List.fold_left (fun m x -> M.add x (x * 2) m) M.empty l
let test name reset f =
  reset ();
  fuel := 3000;
  Buffer.clear out;
  more := 0;
  let r = match f () with r -> "= " ^ r | exception e -> "! " ^ Printexc.to_string e in
  print_string (name ^ ": " ^ Buffer.contents out ^ (if !more = 0 then "" else "..." ^ string_of_int !more ^ " ") ^ r ^ "\n")
|}

let () =
  match Array.to_list Sys.argv with
  | [ _; seed; files; functions; depth; dir ] ->
      let write f s = Out_channel.with_open_bin (Filename.concat dir f) (fun oc -> output_string oc s) in
      let files = int_of_string files in
      write "rlib.ml" library;
      for i = 1 to files do
        st := Random.State.make [| int_of_string seed; i |];
        write (spf "r%d.ml" i) (file i (int_of_string functions) (int_of_string depth))
      done;
      write "random.ml" (String.concat "" (List.init files (fun i -> spf "module _ = R%d\n" (i + 1))) ^ "let () = print_endline \"end\"\n")
  | _ -> prerr_endline "random_programs SEED FILES FUNCTIONS DEPTH DIR"; exit 2
