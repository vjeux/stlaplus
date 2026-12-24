(* Every [match], [function], [try] and every [let] or parameter with a pattern becomes a list of steps, see [steps_of] in
   [Lower]. Here each of them is tried out: values are made from the patterns of the source, the steps run on them, and they must
   choose the same case, and give the same values to its variables, as the patterns do when one reads them one after the other.
   The reading in [fits] is on purpose as plain as possible, and shares nothing with [Lower]. *)

open Asttypes
open Typedtree
open Ir

type value =
  | Num of int  (** also characters, constant constructors, unit *)
  | Blk of int * value array
  | Str of string
  | Flo of float
  | Box of string  (** a boxed number *)
  | Ext of int  (** the constructor of an exception *)
  | Lzy of value
  | Other of int  (** a value that nothing is known about *)

(** What the source says about one [match]. *)
type case = { pattern : pattern; guarded : bool }

(** True while the steps are made for a trial: then a case only says which one it is, see [arrived]. *)
let on = ref false

let trials = ref 0
let matches = ref 0

exception Stuck of string

(* ---------------------------------------------------------------- names in the texts of operations *)

(** The literals in the texts of comparisons. *)
let literals : (string, string) Hashtbl.t = Hashtbl.create 1000

(* ---------------------------------------------------------------- constructors of exceptions *)

let exts : (exp * int) list ref = ref []
let ext_number same e = match List.find_opt (fun (x, _) -> same x e) !exts with Some (_, n) -> n | None -> let n = List.length !exts + 1 in exts := (e, n) :: !exts; n

(** The value of a constant. *)
let fixed same e =
  let rec const = function
    | Cint n -> Num n
    | Cstr s -> Str s
    | Cfloat s -> Flo (float_of_string s)
    | Cint32 n -> Box (Int32.to_string n)
    | Cint64 n -> Box (Int64.to_string n)
    | Cnative n -> Box (Nativeint.to_string n)
    | Cblock (t, l) -> Blk (t, Array.of_list (List.map const l))
    | Cfloats l -> Blk (254, Array.of_list (List.map (fun s -> Flo (float_of_string s)) l))
    | Cfn f -> Other f.fid
    | Cexn _ -> raise Not_found
  in
  let rec go e =
    match List.find_opt (fun (x, _) -> same x e) !exts, e.d with
    | Some (_, n), _ -> Some (Ext n)
    | None, Int n -> Some (Num n)
    | None, Char c -> Some (Num (Char.code c))
    | None, Bool b -> Some (Num (Bool.to_int b))
    | None, Unit -> Some (Num 0)
    | None, Float s -> Some (Flo (float_of_string s))
    | None, Const c -> (try Some (const c) with Not_found -> None)
    | None, Named ("V.ATOM", _) -> Some (Blk (0, [||]))
    | None, (Conv x | Named (_, x)) -> go x
    | None, _ -> None
  in
  go e

(* ---------------------------------------------------------------- the patterns as they are read *)

let constant = function
  | Const_int n -> Num n
  | Const_char c -> Num (Char.code c)
  | Const_string (s, _, _) -> Str s
  | Const_float s -> Flo (float_of_string s)
  | Const_int32 n -> Box (Int32.to_string n)
  | Const_int64 n -> Box (Int64.to_string n)
  | Const_nativeint n -> Box (Nativeint.to_string n)

(** Where a field is in its block, or -1 if the record is its only field. *)
let place (l : Data_types.label_description) =
  match l.lbl_repres with Record_unboxed _ -> -1 | Record_extension _ -> l.lbl_pos + 1 | Record_regular | Record_float | Record_inlined _ -> l.lbl_pos

let part v i =
  if i < 0 then v
  else match v with
    | Blk (_, a) when i < Array.length a -> a.(i)
    (* An exception without arguments is its constructor, which begins with its name. *)
    | Ext n when i = 0 -> Str ("exception " ^ string_of_int n)
    | _ -> raise (Stuck "part of a value")

(** What the variables of a pattern stand for, if the value fits. *)
let rec fits ext p v : (Ident.t * value) list option =
  let all l = List.fold_left (fun r (p, i) -> match r with None -> None | Some a -> Option.map (fun b -> a @ b) (fits ext p (part v i))) (Some []) l in
  match p.pat_desc with
  | Tpat_any -> Some []
  | Tpat_var (id, _, _) -> Some [ id, v ]
  | Tpat_alias (p, id, _, _, _) -> Option.map (fun l -> (id, v) :: l) (fits ext p v)
  | Tpat_constant c -> if constant c = v then Some [] else None
  | Tpat_tuple l -> all (List.mapi (fun i (_, p) -> p, i) l)
  | Tpat_record (l, _) -> all (List.map (fun (_, l, p) -> p, place l) l)
  | Tpat_array (_, l) -> ( match v with Blk (_, a) when Array.length a = List.length l -> all (List.mapi (fun i p -> p, i) l) | _ -> None)
  | Tpat_lazy p -> fits ext p (match v with Lzy v -> v | v -> v) (* a constant is its own lazy value *)
  | Tpat_variant (n, None, _) -> if v = Num (Btype.hash_variant n) then Some [] else None
  | Tpat_variant (n, Some p, _) -> ( match v with Blk (_, [| Num h; x |]) when h = Btype.hash_variant n -> fits ext p x | _ -> None)
  | Tpat_or (a, b, _) -> ( match fits ext a v with Some l -> Some l | None -> fits ext b v)
  | Tpat_construct (_, c, l, _) -> (
      let args first = match c.cstr_inlined, l with Some _, [ p ] -> all [ p, -1 ] | _ -> all (List.mapi (fun i p -> p, i + first) l) in
      match c.cstr_tag, v with
      | Cstr_unboxed, _ -> all (List.map (fun p -> p, -1) l)
      | Cstr_constant n, _ -> if v = Num n then Some [] else None
      | Cstr_block n, Blk (m, _) -> if n = m then args 0 else None
      | Cstr_block _, _ -> None
      | Cstr_extension (path, true), _ -> if v = Ext (ext p.pat_env path) then Some [] else None
      | Cstr_extension (path, false), Blk (_, a) when Array.length a > 0 -> if a.(0) = Ext (ext p.pat_env path) then args 1 else None
      | Cstr_extension _, _ -> None)

(** The guards that were asked, the last one first. A guard can do something, so each must be asked as often as the source does it,
    and in the same order. *)
let asked : int list ref = ref []
let ask guards i = asked := i :: !asked; guards.(i)

(** The first case that fits. *)
let read ext cases guards v =
  let rec go i = function
    | [] -> None
    | c :: l -> ( match fits ext c.pattern v with Some binds when (not c.guarded) || ask guards i -> Some (i, binds) | _ -> go (i + 1) l)
  in
  go 0 cases

(* ---------------------------------------------------------------- values that make a difference *)

let state = Random.State.make [| 7 |]
let pick l = List.nth l (Random.State.int state (List.length l))
let other () = Other (Random.State.bits state)

(** The patterns without names, and each alternative on its own. *)
let rec heads p = match p.pat_desc with Tpat_any | Tpat_var _ -> [] | Tpat_alias (p, _, _, _, _) -> heads p | Tpat_or (a, b, _) -> heads a @ heads b | _ -> [ p ]

let rec wild p = match p.pat_desc with Tpat_any | Tpat_var _ -> true | Tpat_alias (p, _, _, _, _) -> wild p | Tpat_or (a, b, _) -> wild a || wild b | _ -> false

let absent used n = List.find_opt (fun i -> not (List.mem i used)) (List.init (max 0 n) Fun.id)

(** A value for a place where the cases have the patterns [ps]. It fits [want], if that is given, except that now and then a
    part of it has something else. *)
let rec make ext ?want (ps : pattern list) : value =
  let l = List.concat_map heads ps in
  let want = match want with Some p when Random.State.int state 8 > 0 -> Some p | _ -> None in
  let wanted = match want with Some p when not (wild p && (heads p = [] || Random.State.bool state)) -> heads p | _ -> [] in
  match l with
  | [] -> other ()
  | first :: _ -> (
      let h = match wanted with [] -> (if Random.State.int state 4 = 0 then None else Some (pick l)) | w -> Some (pick w) in
      let sub f p = if want = None then None else match h with Some h when h == p -> f p | _ -> None in
      (* The parts of a block: for each one the patterns that the cases have there. *)
      let parts n (get : pattern -> (int * pattern) list) =
        Array.init n (fun i ->
            let at p = List.assoc_opt i (get p) in
            let mine = match h with Some h -> sub at h | None -> None in
            let ps = List.filter_map at l in
            match mine with Some want -> make ext ~want ps | None -> make ext ps)
      in
      match first.pat_desc with
      | Tpat_constant _ -> (
          let used = List.filter_map (fun p -> match p.pat_desc with Tpat_constant c -> Some (constant c) | _ -> None) l in
          match h with
          | Some { pat_desc = Tpat_constant c; _ } -> constant c
          | _ -> (
              match List.hd used with
              | Num _ -> Num (match absent (List.filter_map (function Num n -> Some n | _ -> None) used) 300 with Some n -> n | None -> 1000)
              | Str _ -> Str (pick [ ""; "?"; String.concat "" (List.filter_map (function Str s -> Some s | _ -> None) used) ])
              | Flo _ -> Flo 12345.
              | v -> ( match v with Box _ -> Box "12345" | _ -> other ())))
      | Tpat_tuple l0 -> Blk (0, parts (List.length l0) (fun p -> match p.pat_desc with Tpat_tuple l -> List.mapi (fun i (_, p) -> i, p) l | _ -> []))
      | Tpat_record ((_, label, _) :: _, _) ->
          let get p = match p.pat_desc with Tpat_record (l, _) -> List.map (fun (_, l, p) -> max 0 (place l), p) l | _ -> [] in
          let n = Array.length label.lbl_all + match label.lbl_repres with Record_extension _ -> 1 | _ -> 0 in
          if place label < 0 then (parts 1 get).(0) else Blk ((match label.lbl_repres with Record_inlined n -> n | _ -> 0), parts n get)
      | Tpat_array (_, _) ->
          let size p = match p.pat_desc with Tpat_array (_, l) -> List.length l | _ -> 0 in
          let n = match h with Some h -> size h | None -> pick [ 0; 1; 1 + List.fold_left (fun m p -> max m (size p)) 0 l ] in
          Blk (0, parts n (fun p -> match p.pat_desc with Tpat_array (_, q) when List.length q = n -> List.mapi (fun i p -> i, p) q | _ -> []))
      | Tpat_lazy _ -> Lzy (parts 1 (fun p -> match p.pat_desc with Tpat_lazy p -> [ 0, p ] | _ -> [])).(0)
      | Tpat_variant _ -> (
          match h with
          | Some { pat_desc = Tpat_variant (n, None, _); _ } -> Num (Btype.hash_variant n)
          | Some { pat_desc = Tpat_variant (n, Some _, _); _ } ->
              let a = parts 2 (fun p -> match p.pat_desc with Tpat_variant (m, Some p, _) when m = n -> [ 1, p ] | _ -> []) in
              a.(0) <- Num (Btype.hash_variant n);
              Blk (0, a)
          | _ -> if Random.State.bool state then Num 77 else Blk (0, [| Num 77; other () |]))
      | Tpat_construct (_, c0, _, _) -> (
          let tag p = match p.pat_desc with Tpat_construct (_, c, _, _) -> Some c | _ -> None in
          match h with
          | Some ({ pat_desc = Tpat_construct (_, c, args, _); _ } as h) -> (
              let same p = match tag p with Some d -> ( match c.cstr_tag, d.cstr_tag with Cstr_extension (a, _), Cstr_extension (b, _) -> ext h.pat_env a = ext p.pat_env b | a, b -> a = b) | None -> false in
              let get first p = match p.pat_desc with Tpat_construct (_, _, l, _) when same p -> List.mapi (fun i p -> i + first, p) l | _ -> [] in
              (* The fields of a record inside of a constructor are its own fields. *)
              let whole () = (parts 1 (get 0)).(0) in
              match c.cstr_tag with
              | Cstr_unboxed -> whole ()
              | Cstr_constant n -> Num n
              | Cstr_block n ->
                  if c.cstr_inlined <> None then match whole () with Blk (_, a) -> Blk (n, a) | _ -> Blk (n, Array.init 20 (fun _ -> other ())) else Blk (n, parts (List.length args) (get 0))
              | Cstr_extension (p, true) -> Ext (ext h.pat_env p)
              | Cstr_extension (p, false) ->
                  let a = if c.cstr_inlined <> None then match whole () with Blk (_, a) -> a | _ -> Array.init 20 (fun _ -> other ()) else parts (List.length args + 1) (get 1) in
                  a.(0) <- Ext (ext h.pat_env p);
                  Blk (0, a))
          | _ -> (
              (* A constructor that no case names. *)
              let tags f = List.filter_map (fun p -> Option.bind (tag p) (fun c -> f c.Data_types.cstr_tag)) l in
              let const = absent (tags (function Cstr_constant n -> Some n | _ -> None)) c0.cstr_consts in
              let block = absent (tags (function Cstr_block n -> Some n | _ -> None)) c0.cstr_nonconsts in
              let many () = Array.init 20 (fun _ -> other ()) in
              match c0.cstr_tag, const, block with
              | Cstr_extension _, _, _ -> if Random.State.bool state then Ext 0 else (let a = many () in a.(0) <- Ext 0; Blk (0, a))
              | _, Some n, Some m -> if Random.State.bool state then Num n else Blk (m, many ())
              | _, Some n, None -> Num n
              | _, None, Some m -> Blk (m, many ())
              | _, None, None -> make ext ?want l))
      | _ -> other ())

(* ---------------------------------------------------------------- the steps as they run *)

(** A variable of type unit has no value in Blood, so there is nothing to compare. *)
let unit_ = mk V (Named ("nothing", int 0))
let nothing = Other (-1)

(** The end of a case: which one, and what its variables stand for. *)
let arrived i vars = mk V (Block (i, "probe", vars))
let guard i = mk B (Named ("probe", int i))

let run same roots guards positions steps =
  let env : (int, value) Hashtbl.t = Hashtbl.create 10 in
  let number text =
    (* The second operand in the text of an operation: a number, or the name of a constant. *)
    let i = String.rindex text ',' in
    let j = match String.index_from_opt text i ')' with Some j -> j | None -> String.length text in
    let s = String.trim (String.sub text (i + 1) (j - i - 1)) in
    match int_of_string_opt s with Some n -> n | None -> ( match Hashtbl.find_opt positions s with Some n -> n | None -> raise (Stuck ("no place for " ^ s)))
  in
  let rec eval e =
    match List.find_opt (fun (r, _) -> same r e) roots, List.find_opt (fun (x, _) -> same x e) !exts with
    | Some (_, v), _ -> v
    | None, Some (_, n) -> Ext n
    | None, None -> (
        match e.d with
        | Var v -> ( match Hashtbl.find_opt env v.vid with Some x -> x | None -> raise (Stuck ("the variable " ^ v.vname)))
        | Unit -> Num 0
        | Int n | Const (Cint n) -> Num n
        | Char c -> Num (Char.code c)
        | Bool b -> Num (Bool.to_int b)
        | Float s | Const (Cfloat s) -> Flo (float_of_string s)
        | Const (Cstr s) -> Str s
        | Const (Cint32 n) -> Box (Int32.to_string n)
        | Const (Cint64 n) -> Box (Int64.to_string n)
        | Const (Cnative n) -> Box (Nativeint.to_string n)
        | Named ("probe", { d = Int i; _ }) -> Num (Bool.to_int (ask guards i))
        | Named ("nothing", _) -> nothing
        | Conv x -> eval x
        | Let (v, a, b) -> Hashtbl.replace env v.vid (eval a); eval b
        | If (c, a, b) -> if truth c then eval a else eval b
        | And _ | Or _ | Test _ -> Num (Bool.to_int (truth e))
        | Op ({ name = "field" | "ffield"; text; _ }, [ a ]) -> part (eval a) (number text)
        | Op ({ name = "part"; text; _ }, [ a ]) -> part (eval a) (number (String.sub text 0 (String.rindex text ',')))
        | Op ({ name = "forced_value"; _ }, [ a ]) -> ( match eval a with Lzy v -> v | v -> v)
        | Op ({ name = "forced"; _ }, [ _ ]) -> Num 1
        | Op ({ res = B; _ }, _) -> Num (Bool.to_int (truth e))
        | Glob _ | Named _ | Const _ -> Ext (ext_number same e)
        | _ -> raise (Stuck "expression"))
  and truth e =
    match e.d with
    | And (a, b) -> truth a && truth b
    | Or (a, b) -> truth a || truth b
    | Test (a, ls) ->
        let v = eval a in
        List.exists
          (fun l ->
            match l, v with
            | Lcon (_, k), Num n -> k = (2 * n) + 1
            | Lcon (_, k), Blk (n, _) -> k = 2 * n
            | Lint k, Num n -> k = n
            | Lchar c, Num n -> Char.code c = n
            | Lvariant (_, h), (Num n | Blk (_, [| Num n; _ |])) -> h = n
            | Lcon _, (Str _ | Flo _ | Box _ | Ext _ | Lzy _) -> raise (Stuck "constructor of something else")
            | _ -> false)
          ls
    | Op ({ name = "not"; _ }, [ a ]) -> not (truth a)
    | Op ({ name = "size"; text; _ }, [ a ]) ->
        let i = String.rindex text ' ' in
        let n = int_of_string (String.sub text (i + 1) (String.length text - i - 1)) in
        ( match eval a with Blk (_, x) -> Array.length x = n | _ -> raise (Stuck "size"))
    | Op ({ name = "is"; text; _ }, [ a ]) -> ( match eval a with Str s -> s = Hashtbl.find literals text | Other _ -> false | _ -> raise (Stuck "text"))
    | Op ({ name = "streq" | "eqboxed" | "%eqfloat" | "same"; _ }, [ a; b ]) -> eval a = eval b
    | _ -> ( match eval e with Num n -> n <> 0 | _ -> raise (Stuck "condition"))
  in
  (* None: went through all steps without a [Done]. *)
  let rec go steps =
    match steps with
    | [] -> None
    | Done e :: _ -> Some (last e)
    | Bind (v, a) :: l -> Hashtbl.replace env v.vid (eval a); go l
    | When (c, a) :: l -> if truth c then ( match go a with None -> go l | r -> r) else go l
    | Switch (x, arms, _) :: l -> (
        match List.find_opt (fun (ls, _) -> truth (mk B (Test (x, ls)))) arms with
        | Some (_, a) -> ( match go a with None -> go l | r -> r)
        | None -> go l)
    | Attempt _ :: _ -> raise (Stuck "attempt")
  and last e =
    match e.d with
    | Block (i, "probe", vars) -> Some (i, List.map eval vars)
    | Conv e -> last e
    | Let (v, a, b) -> Hashtbl.replace env v.vid (eval a); last b
    | If (c, a, b) -> if truth c then last a else last b
    | Cases l -> ( match go l with Some r -> r | None -> raise (Stuck "no end"))
    | Raise _ | Trap _ -> None
    | _ -> raise (Stuck "end of a case")
  in
  match go steps with Some r -> r | None -> None

let rec show = function
  | Num n -> string_of_int n
  | Blk (t, a) -> Printf.sprintf "%d(%s)" t (String.concat ", " (List.map show (Array.to_list a)))
  | Str s -> Printf.sprintf "%S" s
  | Flo x -> string_of_float x
  | Box s -> s ^ "L"
  | Ext n -> "exception " ^ string_of_int n
  | Lzy v -> "lazy " ^ show v
  | Other _ -> "_"

(** Tries out the steps that [build] makes for the cases. [roots] says which expressions have the value or its parts; it can
    change the value, if one of them is a constant. *)
let check ~complain ~ext ~same ~positions ~total ~(roots : value -> value * (exp * value) list) (cases : case list) (build : unit -> step list) =
  let steps =
    let old = !lowering in
    on := true;
    lowering := false;
    Fun.protect ~finally:(fun () -> on := false; lowering := old) build
  in
  incr matches;
  let ext env path = ext_number same (ext env path) in
  let ps = List.map (fun c -> c.pattern) cases in
  (* All constructors of exceptions get their numbers first. *)
  let rec names p =
    (match p.pat_desc with Tpat_construct (_, { cstr_tag = Cstr_extension (path, _); _ }, _, _) -> ignore (ext p.pat_env path) | _ -> ());
    match p.pat_desc with
    | Tpat_any | Tpat_var _ | Tpat_constant _ | Tpat_variant (_, None, _) -> ()
    | Tpat_alias (p, _, _, _, _) | Tpat_lazy p | Tpat_variant (_, Some p, _) -> names p
    | Tpat_or (a, b, _) -> names a; names b
    | Tpat_tuple l -> List.iter (fun (_, p) -> names p) l
    | Tpat_construct (_, _, l, _) | Tpat_array (_, l) -> List.iter names l
    | Tpat_record (l, _) -> List.iter (fun (_, _, p) -> names p) l
  in
  List.iter names ps;
  let n = List.length cases in
  let bad = ref false in
  for t = 0 to (12 * n) + 8 do
    if not !bad then begin
      let v = if t < 12 * n then make ext ~want:(List.nth ps (t mod n)) ps else make ext ps in
      let v, roots = roots v in
      let guards = Array.init n (fun _ -> Random.State.int state 3 > 0) in
      asked := [];
      let result = read ext cases guards v in
      let mine_asked = !asked in
      asked := [];
      match result with
      | None when total -> () (* No such value exists. *)
      | r -> (
          incr trials;
          let show_result = function None -> "no case" | Some (i, l) -> Printf.sprintf "case %d with %s" (i + 1) (String.concat ", " (List.map show l)) in
          let mine = Option.map (fun (i, binds) -> i, List.map (fun id -> List.assoc id (List.map (fun (a, b) -> Ident.unique_name a, b) binds)) (List.map Ident.unique_name (pat_bound_idents (List.nth ps i)))) r in
          match run same roots guards positions steps with
          | _ when !asked <> mine_asked ->
              let show_asked l = String.concat ", " (List.rev_map (fun i -> string_of_int (i + 1)) l) in
              bad := true;
              complain (Printf.sprintf "with %s the guards of the cases %s are asked, and not %s" (show v) (show_asked !asked) (show_asked mine_asked))
          | theirs -> if not (match mine, theirs with Some (i, l), Some (j, m) -> i = j && List.for_all2 (fun a b -> b = nothing || a = b) l m | None, None -> true | _ -> false) then (bad := true; complain (Printf.sprintf "%s goes to %s, but its steps to %s" (show v) (show_result mine) (show_result theirs)))
          | exception Stuck s -> bad := true; complain (Printf.sprintf "the steps cannot be tried out with %s: %s" (show v) s))
      | exception Stuck s -> bad := true; complain (Printf.sprintf "the patterns cannot be read with %s: %s" (show v) s)
    end
  done
