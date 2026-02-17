package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;


import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;	
import java.util.Stack;

import org.apache.log4j.Logger;

import java_cup.internal_error;
import java_cup.parse_action;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.symboltable.visitors.DumpSymbolTableVisitor;

public class SemanticAnalyzer extends VisitorAdaptor {
	
	
	
	// Init
	boolean errorDetected = false;
	Logger log = Logger.getLogger(getClass());

	public void report_error(String message, SyntaxNode info) {
		errorDetected = true;
		StringBuilder msg = new StringBuilder(message);
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.error(msg.toString());
	}

	public void report_info(String message, SyntaxNode info) {
		StringBuilder msg = new StringBuilder(message); 
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.info(msg.toString());
	}
	
	
	public boolean passed() {
		return !errorDetected;
	}
	
	// Semantic Pass
	public int nVars = 0;
	private static final boolean printUsage = true;
	
	private Struct boolTypeSt = Tab.find("bool").getType();
	
	// ================================== Program ================================== 
	private Obj currProgramObj;
	private boolean mainFound = false;
	
	@Override
	public void visit(ProgramName programName) {
		currProgramObj = Tab.insert(Obj.Prog, programName.getName(), Tab.noType);
		Tab.openScope();
			
	}
	
	@Override
	public void visit(Program program) {
		nVars = Tab.currentScope().getnVars();
		
		
		Tab.chainLocalSymbols(currProgramObj);
		Tab.closeScope();
		currProgramObj = null;
		if(!mainFound) {
			report_error("Ne postoji main funkcija", program);
		}
	}
	// ================================== Type ================================== 
	private Struct currTypeSt;
	
	@Override
	public void visit(Type type) {
		Obj typeObj = Tab.find(type.getType()); // probam da nadjem tip
		// tip ne postoji
		if(typeObj == Tab.noObj) {
			report_error("Nepostojeci tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}
		// obj cvor postoji ali nije kind Type, vec je npr Prog
		else if(typeObj.getKind() != Obj.Type) { 
			report_error("Neispravan tip: " + type.getType(), type);
			currTypeSt = Tab.noType;
		}else {
			currTypeSt = typeObj.getType(); // dohvatam strukturni cvor
		}
			
	}
	
	// ================================== ConstDecl ================================== 	
	private int currConstVal;
	private Struct currConstTypeSt;
	
	@Override
	public void visit(ConstDeclDecl constDeclDecl) {
		Obj constObj = Tab.find(constDeclDecl.getName()); // probam da nadjem deklaraciju u universe
		// deklaracija vec postoji
		if(constObj != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod konstante: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		// int <= bool, char
		if(!currConstTypeSt.assignableTo(currTypeSt)) {
			report_error("Neispravna dodela konstanti: "+constDeclDecl.getName(), constDeclDecl);
			return;
		}
		constObj = Tab.insert(Obj.Con, constDeclDecl.getName(), currTypeSt);
		constObj.setAdr(currConstVal);
	}
	
	@Override
	public void visit(ConstVal_Number constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.intType;
	}
	
	@Override
	public void visit(ConstVal_Char constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = Tab.charType;
	}
	
	@Override
	public void visit(ConstVal_Bool constVal) {
		currConstVal = constVal.getVal();
		currConstTypeSt = boolTypeSt;
	}
	
	// ================================== VarDecl ================================== 		
	@Override
	public void visit(VarDeclDecl_Ident varDecl_Ident) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Ident.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Ident.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Ident.getName(), varDecl_Ident);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Ident.getName(), currTypeSt);
			o.setFpPos(0);
		}
		
			
	}
	
	@Override
	public void visit(VarDeclDecl_Array varDecl_Array) {
		if(currMethObj == null) {
			// pretrazi ceo universe
			if(Tab.find(varDecl_Array.getName()) != Tab.noObj) {
				report_error("Dvostruka deklaracija simbola kod globalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
		}else {
			// pretrazi samo lokalni scope
			if(Tab.currentScope().findSymbol(varDecl_Array.getName()) != null) {
				report_error("Dvostruka deklaracija simbola kod lokalne varijable: " + varDecl_Array.getName(), varDecl_Array);
				return;
			}
			Obj o = Tab.insert(Obj.Var, varDecl_Array.getName(), new Struct(Struct.Array, currTypeSt));
			o.setFpPos(0);
		}

		
			
	}
	
	// ================================== MethodDecl ================================== 
	private Obj currMethObj;
	private int currMethFormalParamCnt;
	private boolean returnHappened;
	@Override
	public void visit(MethodDeclRetName_T meth) {

		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) {
			report_error("Funkcija main ima nevalidan povratni tip", meth);
			return;
		}
			
		returnHappened = false;
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), currTypeSt);
		
		// code
		meth.obj = currMethObj;
		
		Tab.openScope();
	}
	
	@Override
	public void visit(MethodDeclRetName_V meth) {
	
		Obj methObj = Tab.find(meth.getName());
		if(methObj != Tab.noObj) {
			report_error("Dvostruka definicija metode: " + meth.getName(), meth);
			return;
		}
		
		if(meth.getName().equals("main")) 
			mainFound = true;
		
		returnHappened = true; // jer nam nije bitno dal ima return ili ne
		
		currMethFormalParamCnt = 0;
		currMethObj = Tab.insert(Obj.Meth, meth.getName(), Tab.noType);
		
		// code
		meth.obj = currMethObj;
		
		Tab.openScope();	
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		
		currMethObj.setLevel(currMethFormalParamCnt);
		Tab.chainLocalSymbols(currMethObj);
		Tab.closeScope();
		
		if(!returnHappened) {
			report_error("Funkcija nema return: " +currMethObj.getName(), methDecl);
		}
		
		returnHappened = false;
		currMethObj = null;
	}
	
	// ================================== FormParamDecl ================================== 
	
	@Override
	public void visit(FormParamDecl_Ident decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		currMethObj.setLevel(currMethFormalParamCnt);
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), currTypeSt);
		o.setFpPos(1);
	}
	
	@Override
	public void visit(FormParamDecl_Array decl) {
		if(currMethObj.getName().equals("main")) {
			report_error("Funkcija main ne sme imati formalne parametre", decl);
			return;
		}
		currMethFormalParamCnt++;
		currMethObj.setLevel(currMethFormalParamCnt);
		// pretrazi samo lokalni scope
		if(Tab.currentScope().findSymbol(decl.getName()) != null) {
			report_error("Dvostruka deklaracija simbola kod formalnog parametra: " + decl.getName(), decl);
			return;
		}
		Obj o = Tab.insert(Obj.Var, decl.getName(), new Struct(Struct.Array, currTypeSt));
		o.setFpPos(1);
		
	}
	
	// ================================== EnumDecl ================================== 
	private Struct currEnumSt;
	private int currEnumVal;
	
	@Override
	public void visit(EnumDeclName enumStart) {
		if(Tab.find(enumStart.getName()) != Tab.noObj) {
			report_error("Dvostruka definicija simbola kod nabrajanja: " + enumStart.getName(), enumStart);
			return;
		}
		
		currEnumVal = 0;
		
		currEnumSt =  new Struct(Struct.Enum);
		
		Tab.insert(Obj.Type, enumStart.getName(), currEnumSt);
		Tab.openScope();
		
	}
	
	@Override
	public void visit(EnumDecl enumEnd) {

		Tab.chainLocalSymbols(currEnumSt); // chain membere
		Tab.closeScope();
		currEnumSt = null;
	}
	
	@Override
	public void visit(EnumValue_Ident ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
			
	}
	
	@Override
	public void visit(EnumValue_IdentEqNum ident) {
		if(Tab.currentScope().findSymbol(ident.getName()) != null) {
			report_error("Dvostruka definicija simbola: " + ident.getName(), ident);
			return;
		}
		currEnumVal = ident.getValue();
		Obj o = Tab.insert(Obj.Con, ident.getName(), Tab.intType);
		o.setAdr(currEnumVal++);
		
	}
	// ================================== Statements ================================== 
	
	// ================================== Statement_Read ==================================
	@Override
	public void visit(Statement_Read stm) {
		Obj o = stm.getDesignator().node.obj;
		
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni simbol za operaciju read: " + o.getName(), stm);
			return;
		}
		
		if(o.getType() != Tab.intType && o.getType() != Tab.charType && o.getType() != boolTypeSt) {
			report_error("Nevalidni tip za operaciju read: " + o.getName(), stm);
			return;
		}
		
	}
	// ================================== Statement_Print ==================================
	@Override
	public void visit(Statement_Print stm) {
		Struct st = stm.getExpr().node.struct;
		
		if(st == Tab.noType)
		{
			report_error("Nevalidan argument za print", stm);
			return;
		}
			
		
		if(st != Tab.intType && st != Tab.charType && st != boolTypeSt) {
			report_error("Nevalidni tip za operaciju print",  stm);
			return;
		}
			
	}
		
		
	// ================================== Statement_Return ==================================
		
	@Override
	public void visit(Statement_Return stm) {
		returnHappened = true;
		if(!currMethObj.getType().equals(Tab.noType)) {
			report_error("Funkcija ima povratnu vrednost a vraceno je void: " + currMethObj.getName(),  stm);
		}
	}
	
	@Override
	public void visit(Statement_ReturnExpr stm) {
		returnHappened = true;
		Struct st = stm.getExpr().node.struct;
		Struct methRetSt = currMethObj.getType();
		
		
		if(currMethObj.getType().equals(Tab.noType)) {
			report_error("Funkcija ne sme vracati nista jer void: " + currMethObj.getName(),  stm);
			return;
		}
		// za enum
		if(stm.getExpr().node.isExprSingleEnum && methRetSt != Tab.intType) {
			st = stm.getExpr().node.enumTypeSt;
		}
//		System.out.println("Expr tip: " + st.getKind() + " Meth ret tip: " + methRetSt.getKind());
		if(!st.assignableTo(methRetSt)) {
			report_error("Povratna vrednost se ne slaze sa tipom koji se vraca iz funkcije " + currMethObj.getName(), stm);
			return;
		}
		
	}
	
	// ================================== Statement_Break ==================================
	@Override
	public void visit(Statement_Break stm) {
		if(swRecLevel == 0 && forRecLevel == 0 && doWhileRecLevel == 0 && forEachRecLevel == 0) {
			report_error("Nevalidno koriscenje 'break', izvan for, switch i do while", stm);
			return;
		}
	}
	
	// ================================== Statement_Continue ==================================
	@Override
	public void visit(Statement_Continue stm) {
		if(forRecLevel == 0 && doWhileRecLevel == 0 && forEachRecLevel == 0) {
			report_error("Nevalidno koriscenje 'continue', izvan for i do while", stm);
			return;
		}
	}
	// ================================== Statement_Switch ==================================
	private int swRecLevel = 0;
	private HashMap<Integer, HashSet<Integer>> caseMap = new HashMap<Integer, HashSet<Integer>>();
	
	private HashMap<Integer, Integer> swDefaultCount = new HashMap<Integer, Integer>();
	@Override
	public void visit(SwitchBeginAndExpr switchBegin) {
		swRecLevel++;
		if(switchBegin.getExpr().node.struct != Tab.intType) {
			report_error("Expr u switch mora biti int tipa", switchBegin);
			return;
		}
	}
	
	@Override
	public void visit(CaseBegin cs) {
		if(!caseMap.containsKey(swRecLevel)) 
			caseMap.put(swRecLevel, new HashSet<Integer>());
		
		
		if(caseMap.get(swRecLevel).contains(cs.getVal())) {
			report_error("Jedan switch ne sme imati istu case granu", cs);
			return;
		}
		
		caseMap.get(swRecLevel).add(cs.getVal());
		
		
	}
	
	@Override
	public void visit(CaseBeginDefault CaseBeginDefault) {
		if(!swDefaultCount.containsKey(swRecLevel)) 
			swDefaultCount.put(swRecLevel, 0);
		swDefaultCount.put(swRecLevel, swDefaultCount.get(swRecLevel)+1) ;
		if(swDefaultCount.get(swRecLevel) > 1) {
			report_error("Default grana vise od jednom", CaseBeginDefault);
		}
	}
	
	@Override
	public void visit(Statement_Switch switchEnd) {
		if(caseMap.containsKey(swRecLevel)) {
			caseMap.remove(swRecLevel);
		}
		
		if(swDefaultCount.containsKey(swRecLevel)) {
			swDefaultCount.remove(swRecLevel);
		}
		swRecLevel--;
	}
	
	
	
	// ================================== Statement_For ==================================
	private int forRecLevel = 0;
	
	@Override
	public void visit(ForBegin forBegin) {
		forRecLevel++;
		
	}
	
	
	
	@Override
	public void visit(Statement_For forEnd) {
		
		forRecLevel--;
		// implicitno podrzano
//		if(forEnd.getOptionalCondition() instanceof OptionalCondition_Exist) {
//			OptionalCondition_Exist oe = (OptionalCondition_Exist) forEnd.getOptionalCondition();
//			
//		}
	}
	// ================================== Statement_DoWhile ==================================
	private int doWhileRecLevel = 0;
	@Override
	public void visit(DoWhileBegin doWhileBegin) {
		doWhileRecLevel++;
	}	
	
	@Override
	public void visit(DoWhileCondBegin doWhileCondBegin) {
		doWhileRecLevel--;
	}
	// ================================== Statement_ForEach ==================================
	private Obj foreachNodeObj = null;
	private int forEachRecLevel = 0;
	@Override
	public void visit(ForEachDesig forEachDesig) {
		foreachNodeObj = forEachDesig.getDesignator().node.obj;
		forEachRecLevel++;
	}
	@Override
	public void visit(ForEachEnd ForEachEnd) {
		forEachRecLevel--;
	}
	@Override
	public void visit(ForEachDesigArr forEachDesigArr) {
		Obj o = forEachDesigArr.getDesignator().node.obj;
		if(o == Tab.noObj)return;
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol nije nizovskog tipa [foreach]: " + o.getName(), forEachDesigArr);
			return;
		}
		// za enum
		Struct arrTypeSt = o.getType().getElemType() ;
		if(foreachNodeObj.getType() == Tab.intType && o.getType().getElemType().getKind() == Struct.Enum) {
			arrTypeSt = Tab.intType;
		}
		if(!arrTypeSt.assignableTo(foreachNodeObj.getType())) {
			report_error("Nevalidni tipovi foreach petlja",  forEachDesigArr);
			return;
		}
		
	}
	// ================================== ActParams ================================== 	
	
	class ActParamsParser extends VisitorAdaptor {
		ArrayList<Node> actParsArrayList;
		Stack<ArrayList<Node>> stack = new Stack<>();
		
		
		@Override
		public void visit(ActParamsBegin ActParamsBegin) {
			stack.push(new ArrayList<Node>());
		}
		
		@Override
		public void visit(ActParams_Exist par) {
			actParsArrayList = stack.pop();
		}
		
		@Override
		public void visit(ActParams_E par) {
			actParsArrayList = stack.pop();
		}
		
		@Override
		public void visit(ActParam par) {
			stack.peek().add(par.getExpr().node);
		}
	}
	
	void parseActParams(Obj method, SyntaxNode sn, ActParamsParser parser) {

		ArrayList<Node> actParamsArrayList = parser.actParsArrayList;
				
		if(method.getLevel() != actParamsArrayList.size()) {
//			System.out.println(method.getLevel() +" "+actParamsArrayList.size());
			report_error("Broj stvarnih parametara nije isti pri pozivu funkcije: " + method.getName(), sn);
			
			return;
		}
				
		Collection<Obj> locals = null;
		if(method == currMethObj) 
			// DIREKTNA REKURZIJA, JOS NIJE ULANCANO SYMBOLS
			locals = Tab.currentScope().getLocals().symbols();
		else 
			locals = method.getLocalSymbols();

		int i = 0;
		DumpSymbolTableVisitor visitor = new DumpSymbolTableVisitor();

		for(Obj formalParam: locals) {
			if(i==method.getLevel())break;
					
			Node actNode = actParamsArrayList.get(i);
			Struct actSt = actNode.struct;
			// za enum
			if(actNode.isExprSingleEnum && formalParam.getType() != Tab.intType) {
				actSt = actNode.enumTypeSt;
			}
			if(!actSt.assignableTo(formalParam.getType())) {
				report_error("Stvarni argument nije istog tipa kao formalni: "+formalParam.getName() ,  sn);
			}
			if(printUsage) {
				visitor.visitObjNode(formalParam);
				report_info("Upotreba formalnog parametra (" + formalParam.getName()+ ") metode "+ method.getName()+": **"+ visitor.getOutput()+"**", sn);
			}
			i++;
		}	
	}

	// ================================== DesignatorStatement ================================== 
	
	// ================================== DesignatorStmt_Assign ================================== 
	@Override
	public void visit(DesignatorStmt_Assign dsAssign) {
		
		Obj o = dsAssign.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip kome se dodeljuje: " + o.getName(), dsAssign);
			return;
		}
		
		// zbog enuma
//		System.out.println("Is Expr Single Enum Type: " + dsAssign.getExpr().node.isExprSingleEnum);
		Struct exprStruct = dsAssign.getExpr().node.struct; // u struct je tip expr
		Struct desigStruct = dsAssign.getDesignator().node.obj.getType(); 
		
		if(dsAssign.getExpr().node.isExprSingleEnum && desigStruct != Tab.intType) {
			exprStruct = dsAssign.getExpr().node.enumTypeSt;
			
		}
		
		//
//		System.out.println("Expr tip: " + exprStruct.getKind() + " Desig tip: " + desigStruct.getKind());
		if(!exprStruct.assignableTo(desigStruct)) {
			report_error("Nevalidna dodela simbolu: " + o.getName(), dsAssign);
			return;
		}
	}
	
	
	// ================================== DesignatorStmt_Inc ================================== 
	@Override
	public void visit(DesignatorStmt_Inc dsInc) {
		Obj o = dsInc.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se inkrementira: " + o.getName(), dsInc);
			return;
		}
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se inkrementira: " + o.getName(), dsInc);
			return;
		}
	}
	
	// ================================== DesignatorStmt_Dec ================================== 
	@Override
	public void visit(DesignatorStmt_Dec dsDec) {
		Obj o = dsDec.getDesignator().node.obj;
		if(o == Tab.noObj)
			return;
		
		if(o.getKind() != Obj.Var && o.getKind() != Obj.Elem) {
			report_error("Nevalidni tip koji se dekrementira: " + o.getName(), dsDec);
			return;
		}	
		
		if(o.getType() != Tab.intType) {
			report_error("Samo tip int sme da se dekrementira: " + o.getName(), dsDec);
			return;
		}
	}
		
	// ================================== DesignatorStmt_Call ================================== 
	@Override
	public void visit(DesignatorStmt_Call dsCAll) {
		Obj method = dsCAll.getDesignator().node.obj;
		
		if(method == Tab.noObj)
			return;
		
		if(method.getKind() != Obj.Meth) {
			report_error("Simbol mora biti globalna funkcija glavnog programa: " + method.getName(), dsCAll);
			return;
		}	
		// params
		ActParamsParser parser = new ActParamsParser();
		dsCAll.getActParams().traverseBottomUp(parser);
		parseActParams(method, dsCAll, parser);
	}

	
	// ================================== Condition ==================================
	@Override
	public void visit(Condition cond) {
		
		if(cond.getCondTerms().struct!= boolTypeSt) {
			report_error("Uslov nije bool tipa", cond);
			cond.struct = Tab.noType;
			return;
		}
		cond.struct = boolTypeSt;
			
	}
	
	//  ================================== OR ==================================
	@Override
	public void visit(CondTermsList condTerm) {
		Struct left = condTerm.getCondTerms().struct;
		Struct right = condTerm.getCondTerm().struct;
		if(left != boolTypeSt || right != boolTypeSt) {
			report_error("OR sa nebool vrednostima", condTerm);
			condTerm.struct = Tab.noType;
			return;	
		}

		condTerm.struct = boolTypeSt;
	}
	@Override
	public void visit(CondTerms_Term condTerm) {
		condTerm.struct = condTerm.getCondTerm().struct;
	}
	@Override
	public void visit(CondTerm condTerm) {
		condTerm.struct = condTerm.getCondFacts().struct;
	}
	
	
	
	//  ================================== AND ==================================
	@Override
	public void visit(CondFactsList condFact) {
		Struct left = condFact.getCondFacts().struct;
		Struct right = condFact.getCondFact().struct;
		if(left != boolTypeSt || right != boolTypeSt) {
			report_error("AND sa nebool vrednostima", condFact);
			condFact.struct = Tab.noType;
			return;
		}
		condFact.struct = boolTypeSt;
	}
	@Override
	public void visit(CondFacts_Fact condFact) {
		condFact.struct = condFact.getCondFact().struct;
	}
	
	// ================================== Relop ==================================
	@Override
	public void visit(CondFact_Relop condFact) {
		Struct left = condFact.getNonTernary().node.struct;
		Struct right = condFact.getNonTernary1().node.struct;
	
		if(!left.compatibleWith(right)) {
			report_error("Logicki operandi nisu kompatibilni.", condFact);
			condFact.struct = Tab.noType;
			return;
		}
		
		if(left.isRefType() || right.isRefType()) {
			if(!(condFact.getRelop() instanceof Relop_Eq || condFact.getRelop() instanceof Relop_Ne)) {
				report_error("Za nizove se koristi == ili !=", condFact);
				condFact.struct = Tab.noType;
				return;
			}
			
		}
		
		// ? potrebno
		if((left != Tab.intType && right != Tab.intType) &&
				!(condFact.getRelop() instanceof Relop_Eq || condFact.getRelop() instanceof Relop_Ne)) {
			
			report_error("Neint operandi se mogu porediti samo na == ili !=", condFact);
			condFact.struct = Tab.noType;
			return;
		}
		
		condFact.struct = boolTypeSt;
		
		
	}
	
	@Override
	public void visit(CondFact_Term condFact) {
		
		if(condFact.getNonTernary().node.struct != boolTypeSt) {
			report_error("Logicki operand nije bool tipa", condFact);
			condFact.struct = Tab.noType;
			return;
		}
		
		condFact.struct = boolTypeSt;
		
		
	}
	// ================================== Expr ================================== 
	
	// ================================== Expr_Ternary ================================== 
	@Override 
	public void visit(Expr_Ternary tern) {
		// provera??
		tern.node = new Node();
		Struct expr1St  = tern.getTernaryFirstExpr().getExpr().node.struct;
		Struct expr2St  = tern.getTernarySecondExpr().getExpr().node.struct;
		
		if(!expr1St.equals(expr2St)) {
			report_error("Tipovi expr kod ternarnog operatora moraju biti isti", tern);
			tern.node.struct = Tab.noType;
			return;
		}
		
		tern.node.struct = expr1St; // moze bilo koji
	}
	
	// ================================== Expr_NonTernary ================================== 
	@Override 
	public void visit(Expr_NonTernary nontern) {
		nontern.node = new Node(nontern.getNonTernary().node);	
	}
	@Override 
	public void visit(NonTernary nontern) {
		nontern.node = new Node(nontern.getAddopTerms().node);
	}
	
	// ================================== AddopTerms ================================== 
	@Override 
	public void visit(AddopTermsList term) {
		term.node = new Node();
		term.node.isExprSingleEnum = false; // vise operanda, nema samo enum!
		// provera kompatibilnosti?? vec su int??
		if(term.getAddopTerms().node.struct != Tab.intType || term.getTerm().node.struct != Tab.intType) {
			report_error("Oba term kod sabiranja moraju biti int tipa", term);
			term.node.struct = Tab.noType;
			return;
		}
		
		term.node.struct = Tab.intType ;
		
	}
	@Override 
	public void visit(AddopTerms_Term term) {
		term.node = new Node(term.getTerm().node);		
	}
	@Override 
	public void visit(Term term) {
		term.node = new Node(term.getMulopFactors().node);
	}
	
	// ================================== MulopFactors ==================================
	@Override 
	public void visit(MulopFactorsList fact) {
		fact.node = new Node();
		fact.node.isExprSingleEnum = false; // vise operanda, nema samo enum!
		if(fact.getMulopFactors().node.struct != Tab.intType || fact.getFactor().node.struct != Tab.intType) {
			report_error("Oba faktora kod mnozenja moraju biti int tipa", fact);
			fact.node.struct = Tab.noType;
			return;
		}
		
		fact.node.struct = Tab.intType;
	}
	
	@Override 
	public void visit(MulopFactors_Factor fact) {
		fact.node = new Node(fact.getFactor().node);	
	}
	
	// ================================== Factor ==================================
	// [-] factor
	@Override 
	public void visit(Factor fact) {
		fact.node = new Node();
		if(fact.getUnaryMinus() instanceof UnaryMinus_Exist) {
			if(fact.getFactors().node.struct == Tab.intType) {
				// enum ili int
				fact.node.struct = Tab.intType;
				// ako je enum ne sme se negirati tako da
				// ako je enum, postace obican int od sada!
				fact.node.isExprSingleEnum = false; 
			}
			else { 
				report_error("Nevalidni tip za negaciju", fact);
				fact.node.struct = Tab.noType;
			}
			return;
		}
		// nema minus - jos uvek moze biti samo enum
		fact.node.struct = fact.getFactors().node.struct;
		fact.node.enumTypeSt = fact.getFactors().node.enumTypeSt;
		fact.node.isExprSingleEnum = fact.getFactors().node.isExprSingleEnum;
		
		
	}
	
	// postavljanje osnovnih tipova koji mogu biti faktori
	@Override
	public void visit(Factors_Num fact) {
		fact.node = new Node();
		fact.node.struct = Tab.intType;
	}
	@Override
	public void visit(Factors_Char fact) {
		fact.node = new Node();
		fact.node.struct = Tab.charType;
	}
	@Override
	public void visit(Factors_Bool fact) {
		fact.node = new Node();
		fact.node.struct = boolTypeSt;
	}
	@Override
	public void visit(Factors_NewArray fact) { 
		fact.node = new Node();
		// equals?
		if(fact.getExpr().node.struct != Tab.intType) {
			report_error("Broj elemenata niza mora biti int", fact);
			fact.node.struct = Tab.noType;
			return;
		}
		// vec je Type proverio da li postoji tip
		fact.node.struct = new Struct(Struct.Array, currTypeSt);
		
	}
	@Override
	public void visit(Factors_ArrayMax fact) { 
		fact.node = new Node();
		if(fact.getDesignator().node.obj == Tab.noObj) {
			return;
		}
		if(fact.getDesignator().node.obj.getType().getKind() != Struct.Array) {
			report_error("Designator mora biti nizovskog tipa: "+fact.getDesignator().node.obj.getName(), fact);
			fact.node.obj = Tab.noObj;
			fact.node.struct = Tab.noType;
			return;
		}
		
		fact.node.obj = fact.getDesignator().node.obj;
		fact.node.struct = fact.node.obj.getType().getElemType();
		if(fact.node.struct.getKind() == Struct.Enum) {
			
			fact.node.struct = Tab.intType;
			fact.node.isExprSingleEnum = true;
		}
		
	}
	@Override
	public void visit(Factors_Paren fact) {
		fact.node = new Node(fact.getExpr().node);
	}
	@Override
	public void visit(Factors_Designator fact) {
		fact.node = new Node();
		if(fact.getDesignator().node.obj.getKind() == Obj.Meth || 
				fact.getDesignator().node.obj.getKind() == Obj.Prog || 
				fact.getDesignator().node.obj.getKind() == Obj.Type) {
			
			report_error("Nevalidna upotreba simbola kao faktor: " + fact.getDesignator().node.obj.getName(), fact);
			fact.node.obj= Tab.noObj;
			
			return;
		}
		
		if(fact.getDesignator().node.isExprSingleEnum) {
			fact.node.enumTypeSt = fact.getDesignator().node.enumTypeSt; 
			fact.node.struct = Tab.intType; // ovo je tip za expr
			fact.node.isExprSingleEnum =  true; 
		}else
			fact.node.struct = fact.getDesignator().node.obj.getType();
		
//		 System.out.println(fact.struct.getKind());// problem jer vraca tip struct za element struct
	}
	
	@Override
	public void visit(Factors_Call fact) {
		fact.node = new Node();
		Obj method = fact.getDesignator().node.obj;
		if(method == Tab.noObj) {
//			report_error("Simbol faktor ne postoji " + o.getName(), fact);
			fact.node.struct = Tab.noType;
			return;
		}
			
		
		if(method.getKind() != Obj.Meth) {
			report_error("Simbol faktor mora biti globalna funkcija glavnog programa: " + method.getName(), fact);
			fact.node.struct = Tab.noType;
			return;
		}	
		if(fact.getDesignator().node.isExprSingleEnum) {
			
			fact.node.enumTypeSt = fact.getDesignator().node.enumTypeSt; 
			fact.node.struct = Tab.intType; // ovo je tip za expr
			fact.node.isExprSingleEnum =  true; 
		}else
			// kod metoda ovo je povratna vrednost
			fact.node.struct = method.getType(); // enum type ako fja vraca enum
		
		
		// params
		ActParamsParser parser = new ActParamsParser();
		fact.getActParams().traverseBottomUp(parser);
		parseActParams(method, fact, parser);
	}
	
	// ================================== Designator ================================== 
	
	// ================================== Designator_Ident ================================== 
	// u polje obj ubacim tip designatora, nadklase ce proveravati konteksne uslove
	@Override
	public void visit(Designator_Ident designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
			
		designator.node.obj = o; 
		if(o.getType().getKind() == Struct.Enum) {
			
			designator.node.enumTypeSt = o.getType(); // upisem odakle potice ovaj int
			designator.node.isExprSingleEnum = true;
		}
		
		if(printUsage) {
			DumpSymbolTableVisitor visitor = new DumpSymbolTableVisitor();
			visitor.visitObjNode(o);
			switch (o.getKind()) {
			case Obj.Con:
				report_info("Pristup simbolickoj konstanti (" + o.getName() + "): **"+ visitor.getOutput()+"**", designator);
				break;
				
			case Obj.Var:
				if(o.getLevel() == 0) 
					report_info("Pristup globalnoj promenljivi (" + o.getName() + "): **"+ visitor.getOutput()+"**", designator);
				else 
					report_info("Pristup lokalnoj promenljivi (" + o.getName() + "): **"+ visitor.getOutput()+"**", designator);
				
				break;
				
			case Obj.Meth:
				report_info("Poziv globalne funkcije (" + o.getName() + "): **"+ visitor.getOutput()+"**", designator);
				break;
				
			default:
				break;
			}
		}
				
		
		
	}
	
	// ================================== Designator_Array ================================== 
	@Override
	public void visit(Designator_Array designator) {
		designator.node = new Node();
		Obj o = designator.getDesignatorArrayName().node.obj;
		
		if(o == Tab.noObj) {
			designator.node.obj = Tab.noObj;
			return;
		}
		// sigurno je nizovskog tipa
		
		if(designator.getExpr().node.struct != Tab.intType) {
			report_error("Indeksiranje ne int vrednostima", designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		// obj je sad elem tj pristup nizu, struct mu je npr int
		designator.node.obj = new Obj(Obj.Elem, o.getName() + "[?]", o.getType().getElemType());
		if(o.getType().getElemType().getKind() == Struct.Enum) {
			designator.node.enumTypeSt = o.getType().getElemType(); // upisem odakle potice ovaj int
			designator.node.isExprSingleEnum = true;
		}
		if(printUsage) {
			DumpSymbolTableVisitor visitor = new DumpSymbolTableVisitor();
			visitor.visitObjNode(o);
			report_info("Pristup elementu niza (" + designator.node.obj .getName() + "): **"+ visitor.getOutput()+"**", designator);
		}
	}
	
	@Override
	public void visit(DesignatorArrayName designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol nije nizovskog tipa: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		designator.node.obj = o;

	}
	
	// ================================== Designator_IdentDotIdent ================================== 
	@Override
	public void visit(Designator_IdentDotIdent designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog nabrajanja: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getKind() != Obj.Type || o.getType().getKind() != Struct.Enum) {
			report_error("Simbol nije tipa nabrajanja: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
	
		for(Obj field: o.getType().getMembers()) {
			if(field.getName().equals(designator.getField())) {
				designator.node.obj = field; // con int
				designator.node.enumTypeSt = o.getType(); // upisem odakle potice ovaj int 
				
				designator.node.isExprSingleEnum = true;
				return;
			}
		}
		
		report_error("Simbol: " + designator.getField() + " ne postoji u nabrajanju: " + designator.getName(), designator);
	}
	
	// ================================== Designator_Length ================================== 
	@Override
	public void visit(Designator_Length designator) {
		designator.node = new Node();
		Obj o = Tab.find(designator.getName());
		if(o == Tab.noObj) {
			report_error("Upotreba nedefinisanog simbola: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		
		if(o.getType().getKind() != Struct.Array) {
			report_error("Simbol, cija se duzina dohvata, nije nizovskog tipa: " + designator.getName(), designator);
			designator.node.obj = Tab.noObj;
			return;
		}
		designator.node.arrayLenObj = o;
		designator.node.obj = new Obj(Obj.Con, o.getName()+".length", Tab.intType);
	}
	
}
