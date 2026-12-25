(* What OCaml's own compiler makes of the same typed trees. Where OCaml's code depends on rules that nobody can see in the source, this
   asks the compiler instead of having them once more: for recursive values, and for the names of functions. The translation is also
   compared with its code, see [Check.compare_code]. *)

open Lambda

(** The environments in the trees are only outlines. *)
let whole = { Tast_mapper.default with env = (fun _ e -> Load.env e) }

(* ---------------------------------------------------------------- recursive values *)

type answer =
  | Now  (** computed before the others, which can refer to it; it refers to none of them *)
  | Plain  (** a function: there is nothing to compute *)
  | Later of int  (** a block of so many fields is there first, and gets the value then *)
  | Later_function  (** a function behind something that has to be computed *)

let id_of (b : Typedtree.value_binding) = match b.vb_pat.pat_desc with Tpat_var (id, _, _) -> id | _ -> failwith "a pattern in a let rec"
let is_stand_in name = String.starts_with ~prefix:"caml_alloc_dummy" name

(** What [compile_letrec] of value_rec_compiler.ml does with these definitions. *)
let ask (l : Typedtree.value_binding list) : answer list =
  let defs = List.map (fun (b : Typedtree.value_binding) -> id_of b, b.vb_rec_kind, Translcore.transl_exp ~scopes:Debuginfo.Scoped_location.empty_scopes (whole.expr whole b.vb_expr)) l in
  let blocks = ref [] and now = ref [] and functions = ref [] and filled = ref [] in
  let rec read = function
    | Llet (_, _, id, Lprim (Pccall { prim_name; _ }, args, _), rest) when is_stand_in prim_name ->
        blocks := (id, match args with [ Lconst (Const_int n) ] when prim_name <> "caml_alloc_dummy_lazy" -> n | _ -> 1) :: !blocks;
        read rest
    | Llet (_, _, id, _, rest) -> now := id :: !now; read rest
    | Lletrec (l, rest) -> functions := List.map (fun b -> b.id) l; read rest
    | Lsequence (Lprim (Pccall _, [ Lvar id; _ ], _), rest) -> filled := id :: !filled; read rest
    | Lconst _ -> ()
    | _ -> failwith "code for recursive values that this does not know"
  in
  read (Value_rec_compiler.compile_letrec defs lambda_unit);
  if List.rev !filled <> List.rev_map fst !blocks then failwith "blocks for recursive values are filled in another order";
  let l =
    List.map
      (fun (id, _, def) ->
        match List.assoc_opt id !blocks with
        | Some n -> id, Later n
        | None when List.mem id !now -> id, Now
        | None when List.mem id !functions -> id, ( match def with Lfunction _ -> Plain | _ -> Later_function)
        | None -> failwith "a recursive value is nowhere")
      defs
  in
  (* Both groups keep the order of the source. *)
  let own = List.filter_map (fun (id, a) -> if a = Now then Some id else None) l in
  if List.rev !now <> own then failwith "recursive values are computed in another order";
  List.map snd l

(** Those with something to compute, in the order in which they are computed. *)
let order l =
  let l = List.combine l (ask l) in
  let some f = List.filter_map (fun (b, a) -> if f a then Some b else None) l in
  some (fun a -> a = Now) @ some (function Later _ | Later_function -> true | _ -> false)

(* ---------------------------------------------------------------- whole units *)

(** What stands for [__FUNCTION__] here. The code for that is a text without a place, but a call of a C function says where it stands,
    and in which function that is. *)
let asks_name = "name of this function"

let expr (sub : Tast_mapper.mapper) (e : Typedtree.expression) =
  match e.exp_desc with
  | Texp_ident (p, l, ({ val_kind = Val_prim { prim_name = "%loc_FUNCTION"; _ }; _ } as d)) ->
      let e = { e with exp_env = Load.env e.exp_env } in
      let f = { e with exp_desc = Texp_ident (p, l, { d with val_kind = Val_prim (Primitive.simple ~name:asks_name ~arity:1 ~alloc:true) }) } in
      { e with exp_desc = Texp_apply (f, [ Nolabel, Arg { e with exp_desc = Texp_constant (Const_int 0) } ]) }
  | _ -> Tast_mapper.default.expr sub e

let codes : (string * bool, lambda) Hashtbl.t = Hashtbl.create 100

(** The names of units whose calls are not translated, see `leave_out` in main.ml. *)
let without : (string, unit) Hashtbl.t = Hashtbl.create 5

let structure_items (sub : Tast_mapper.mapper) (s : Typedtree.structure) =
  let rec head = function Path.Pident id -> Ident.name id | Path.Pdot (p, _) | Path.Papply (p, _) | Path.Pextra_ty (p, _) -> head p in
  let rec calls (e : Typedtree.expression) = match e.exp_desc with Texp_apply (f, _) -> calls f | Texp_ident (p, _, _) -> Hashtbl.mem without (head p) | _ -> false in
  let stays (i : Typedtree.structure_item) =
    match i.str_desc with Tstr_eval (e, _) -> not (calls e) | Tstr_value (_, l) -> not (List.for_all (fun (b : Typedtree.value_binding) -> calls b.vb_expr) l) | _ -> true in
  Tast_mapper.default.structure sub { s with str_items = List.filter stays s.str_items }

(** The number that [Check] gave an expression. *)
let number : (Typedtree.expression -> int) ref = ref (fun _ -> 0)

let case : type k. (int, unit) Hashtbl.t -> Tast_mapper.mapper -> k Typedtree.case -> k Typedtree.case =
 fun without sub c -> if Hashtbl.mem without (!number c.c_rhs) then { c with c_lhs = sub.pat sub c.c_lhs; c_guard = None; c_rhs = { c.c_rhs with exp_desc = Texp_constant (Const_int 0) } } else Tast_mapper.default.case sub c

(** The compiler names an exception after the main module of the library, `Eio.Fs.E`, if it has that one. When most libraries were
    built it was not there yet, and the name is `Eio__Fs.E`. The file with the typed tree says which modules the compiler had read. *)
let structure_item ~imports name (sub : Tast_mapper.mapper) (i : Typedtree.structure_item) =
  let new_ (c : Typedtree.extension_constructor) = match c.ext_kind with Text_decl _ -> true | Text_rebind _ -> false in
  let rec main n = if n + 1 >= String.length name then name else if name.[n] = '_' && name.[n + 1] = '_' then String.sub name 0 n else main (n + 1) in
  let main = main 0 in
  let i' = Tast_mapper.default.structure_item sub i in
  match i.str_desc with
  | (Tstr_exception { tyexn_constructor = c; _ } | Tstr_typext { tyext_constructors = [ c ]; _ }) when new_ c && not (List.mem main imports) -> { i' with str_env = Env.empty }
  | Tstr_typext { tyext_constructors = l; _ } when List.for_all new_ l && not (List.mem main imports) -> { i' with str_env = Env.empty }
  | _ -> i'

(** The code of a unit, before the compiler makes it better. The cases whose numbers are in [without] do nothing. *)
let code ?(without = Hashtbl.create 1) ~imports name (t : Typedtree.structure) =
  let all = Hashtbl.length without = 0 in
  match Hashtbl.find_opt codes (name, all) with
  | Some c -> c
  | None ->
      let old = !Location.warning_reporter in
      Location.warning_reporter := (fun _ _ -> None);
      Load.at name;
      let it = { whole with expr; structure = structure_items; structure_item = structure_item ~imports name; case = (fun sub c -> case without sub c) } in
      let c = try (Translmod.transl_store_implementation name (it.structure it t, Tcoerce_none)).code with Misc.Fatal_error -> failwith (name ^ ": OCaml's compiler cannot make code of it") in
      Load.at "Nothing";
      Location.warning_reporter := old;
      Hashtbl.replace codes (name, all) c;
      c

let rec iter f c = f c; iter_head_constructor (iter f) c

(** The name that OCaml gives the function around this place. *)
let function_name ~imports name t (loc : Location.t) =
  let found = ref [] in
  iter
    (function
      | Lprim (Pccall { prim_name; _ }, _, (Loc_known { loc = l; _ } as at)) when prim_name = asks_name && l.loc_start = loc.loc_start && l.loc_end = loc.loc_end ->
          found := Debuginfo.Scoped_location.string_of_scoped_location at :: !found
      | _ -> ())
    (code ~imports name t);
  match List.sort_uniq compare !found with [ s ] -> s | _ -> failwith (Printf.sprintf "%s: the name of the function at %d" name loc.loc_start.pos_lnum)

(** The names of classes, and of methods and variables of objects. OCaml keeps them as texts and has blocks for classes, the port makes
    tables of numbers and functions out of both. *)
let objects (t : Typedtree.structure) =
  let classes = ref [] and labels = Hashtbl.create 100 in
  let add s = Hashtbl.replace labels s () in
  let open Tast_iterator in
  let class_field sub (f : Typedtree.class_field) =
    (match f.cf_desc with
    | Tcf_method (n, _, _) | Tcf_val (n, _, _, _, _) -> add n.txt
    | Tcf_inherit (_, _, _, vars, methods) -> List.iter (fun (s, _) -> add s) (vars @ methods)
    | _ -> ());
    default_iterator.class_field sub f
  and class_declaration sub (c : Typedtree.class_declaration) = classes := c.ci_id_class :: !classes; default_iterator.class_declaration sub c
  and expr sub (e : Typedtree.expression) = (match e.exp_desc with Texp_send (_, Tmeth_name s) -> add s | Texp_object _ -> add "" | _ -> ()); default_iterator.expr sub e in
  let it = { default_iterator with class_field; class_declaration; expr } in
  it.structure it t;
  if !classes <> [] then add "";
  !classes, labels

(** The blocks that stand for recursive values in a unit, by kind. Not counted are those of classes, and those of functions for which
    the source has nothing to compute: when there is an object in a function, OCaml keeps the tables of its class outside of it. *)
let stand_ins ~classes c =
  let l = ref [] and kept = Hashtbl.create 10 in
  let rec only_tables ~some = function
    | Llet (_, _, id, _, rest) when String.ends_with ~suffix:"_tables" (Ident.name id) -> only_tables ~some:true rest
    | Lprim (Pmakeblock _, _, _) -> some
    | _ -> false
  in
  iter
    (function
      | Lprim (Pccall { prim_name; _ }, [ Lvar id; def ], _) when String.starts_with ~prefix:"caml_update_dummy" prim_name && only_tables ~some:false def -> Hashtbl.replace kept (Ident.unique_name id) ()
      | _ -> ())
    c;
  iter
    (function
      | Llet (_, _, id, Lprim (Pccall { prim_name; _ }, args, _), _) when is_stand_in prim_name && not (List.exists (Ident.same id) classes || Hashtbl.mem kept (Ident.unique_name id)) ->
          let n = match args with [ Lconst (Const_int n) ] -> n | _ -> 1 in
          let name = Names.ident (Ident.name id) in
          l := (if Ident.name id = "letrec_function_context" then "a function" else if prim_name = "caml_alloc_dummy_lazy" then name ^ ": a lazy value" else if n = 0 then name ^ ": nothing in it" else Printf.sprintf "%s: %d %s" name n (if prim_name = "caml_alloc_dummy_float" then "numbers" else "fields")) :: !l
      | _ -> ())
    c;
  List.sort compare !l

(** A place in the source, as `Assert_failure` and `Match_failure` have it. *)
let place_text file line char = Printf.sprintf "%s, line %d, character %d" file line char

(** Whether a text and two numbers are a place in the source. A program can also have such values of its own. *)
let is_source f = List.mem (Filename.extension f) [ ".ml"; ".mli"; ".mll"; ".mly" ]
let place_of (l : Location.t) = let file, line, char = Location.get_pos_info l.loc_start in place_text file line char

(** The places of the patterns of all `let`. *)
let let_patterns (t : Typedtree.structure) =
  let l = Hashtbl.create 100 in
  let value_binding it (b : Typedtree.value_binding) = Hashtbl.replace l (place_of b.vb_pat.pat_loc) (); Tast_iterator.default_iterator.value_binding it b in
  let it = { Tast_iterator.default_iterator with value_binding } in
  it.structure it t;
  l

(** All texts in the code, and all places in the source. With [~used] only those that are still there when the compiler has thrown away what nobody uses. *)
let texts ?(used = false) c =
  let c = if used then Simplif.simplify_lambda c else c in
  let l = Hashtbl.create 100 in
  let rec constant = function
    | Const_block (0, [ Const_immstring f; Const_int line; Const_int char ]) when is_source f -> Hashtbl.replace l f (); Hashtbl.replace l (place_text f line char) ()
    | Const_immstring s -> Hashtbl.replace l s () | Const_block (_, k) -> List.iter constant k | _ -> () in
  iter
    (function
      | Lprim (Pccall { prim_name; _ }, _, at) when prim_name = asks_name -> Hashtbl.replace l (Debuginfo.Scoped_location.string_of_scoped_location at) ()
      | Lconst k -> constant k
      | Lstringswitch (_, k, _, _) -> List.iter (fun (s, _) -> Hashtbl.replace l s ()) k
      | _ -> ())
    c;
  l
