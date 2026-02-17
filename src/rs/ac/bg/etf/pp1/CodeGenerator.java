package rs.ac.bg.etf.pp1;

import rs.ac.bg.etf.pp1.ast.*;

import java.util.ArrayList;
import java.util.DuplicateFormatFlagsException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Stack;

import org.apache.log4j.Logger;

import java_cup.internal_error;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.mj.runtime.Code;

public class CodeGenerator extends VisitorAdaptor {
	private int mainPc = 0;

	public int getMainPc() {
		return mainPc;
	}
	public CodeGenerator(){
		
        
	}
	public void generateDefaultMethods() {
		// ord i chr 
        Obj ordMeth = Tab.find("ord");
        Obj chrMeth= Tab.find("chr");
        ordMeth.setAdr(Code.pc);
        chrMeth.setAdr(Code.pc);
        Code.put(Code.enter);	Code.put(1);	Code.put(1);
        Code.put(Code.load_n); // arg 0
        Code.put(Code.exit);
        Code.put(Code.return_);
        // len 
        Obj lenMeth = Tab.find("len");
        lenMeth.setAdr(Code.pc);
        Code.put(Code.enter);	Code.put(1);	Code.put(1);
        Code.put(Code.load_n); // arg 0
        Code.put(Code.arraylength);
        Code.put(Code.exit);
        Code.put(Code.return_);
	}
	// ================================== MethodDecl ================================== 

	@Override
	public void visit(MethodDeclRetName_T meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		meth.obj.setAdr(Code.pc);
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);	
	}

	@Override
	public void visit(MethodDeclRetName_V meth) {
		int b1 = meth.obj.getLevel(), b2 = meth.obj.getLocalSymbols().size();
		meth.obj.setAdr(Code.pc);
		if(meth.obj.getName().equals("main"))
			this.mainPc = Code.pc;
		
		Code.put(Code.enter);	Code.put(b1);	Code.put(b2);
	}
	
	@Override
	public void visit(MethodDecl methDecl) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}

	// ================================== Statements ================================== 
	
	// ================================== Statement_Print ==================================
	@Override
	public void visit(Statement_Print stm) {
		int width;
		if(stm.getOptionalPrintParam() instanceof OptionalPrintParam_Exist) 
			width = ((OptionalPrintParam_Exist)(stm.getOptionalPrintParam())).getVal();
		else
			width = 0;
		
		
		// val na exprStack
		Code.loadConst(width);
		if(stm.getExpr().node.struct.equals(Tab.charType)) 
			Code.put(Code.bprint);
		else
			Code.put(Code.print);	
	}
	// ================================== Statement_Read ==================================
	@Override
	public void visit(Statement_Read stm) {
		if(stm.getDesignator().node.obj.getType().equals(Tab.charType)) 
			Code.put(Code.bread);
		else
			Code.put(Code.read);
		Code.store(stm.getDesignator().node.obj);
	}
	// ================================== Statement_Return ==================================
	public void visit(Statement_Return stm) {
		for(int i = 0; i< popCountBeforeReturn; i++)
				Code.put(Code.pop);
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	@Override
	public void visit(ReturnExprBegin returnExprBegin) {
		for(int i = 0; i< popCountBeforeReturn; i++)
			Code.put(Code.pop);
	}
	
	public void visit(Statement_ReturnExpr stm) {
		// retval na exprStack nakon evaluacije izraza
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	// ================================== Statement_Break ==================================
	private HashMap<Integer, ArrayList<Integer>> breakToFix = new HashMap<Integer, ArrayList<Integer>>();
	@Override
	public void visit(Statement_Break stmBreak) {
		if(!breakToFix.containsKey(currRecLevelBreak)) 
			breakToFix.put(currRecLevelBreak, new ArrayList<Integer>());
		
		breakToFix.get(currRecLevelBreak).add(Code.pc+1);
		Code.putJump(0);
	}
	
	// ================================== Statement_Continue ==================================
	private HashMap<Integer, ArrayList<Integer>> continueToFix = new HashMap<Integer, ArrayList<Integer>>();

	@Override
	public void visit(Statement_Continue stmContinue) {
	
		if(!continueToFix.containsKey(currRecLevelContinue)) 
			continueToFix.put(currRecLevelContinue, new ArrayList<Integer>());
		
		continueToFix.get(currRecLevelContinue).add(Code.pc+1);
		Code.putJump(0);
	}
	// ================================== Statement_For ==================================
	private Stack<SyntaxNode> skippedIs = new Stack<SyntaxNode>();
	private Stack<Integer> beginOfForCondition = new Stack<Integer>();
	private boolean skipIPlusPlus = false;
	
	private int currRecLevelBreak = 0, currRecLevelContinue = 0;

	private void fixupBreaks() {
		if(breakToFix.containsKey(currRecLevelBreak)) {
			ArrayList<Integer> breaksToFixArray = breakToFix.get(currRecLevelBreak);
					
			for(int addr: breaksToFixArray) 
				Code.fixup(addr);
					
			breakToFix.remove(currRecLevelBreak);
		}
	}
	
	private void fixupContinue() {
		if(continueToFix.containsKey(currRecLevelContinue)) {
			ArrayList<Integer> continuesToFixArray = continueToFix.get(currRecLevelContinue);
			
			for(int addr: continuesToFixArray) 
				Code.fixup(addr);
			
			continueToFix.remove(currRecLevelContinue);
		}
	}
	
	@Override
	public void visit(BeginOfForCondition beginForCond) {
		beginOfForCondition.push(Code.pc); // loop: bilo da cond postoji ili ne, skakacemo ovde
		currRecLevelBreak++;
		currRecLevelContinue++;
	}

	
	@Override
	public void visit(Statement_For endFor) {
		// fixup continue
		fixupContinue();
		// add i++
		if(endFor.getOptionalDesignatorStatement1() instanceof OptionalDesignatorStatement_Exist) 
			skippedIs.pop().traverseBottomUp(new CodeGenerator());
		
		Code.putJump(beginOfForCondition.pop()); // goto loop
		
		// fixups end of body
		if(endFor.getOptionalCondition() instanceof OptionalCondition_Exist)
			Code.fixup(gotoElse.pop()); 
		// fixup breaks
		fixupBreaks();
		currRecLevelBreak--;
		currRecLevelContinue--;
	}

	
	@Override
	public void visit(BeginSkipIPlusPlus beginForSkip) {
		skipIPlusPlus = true;
	}
	
	@Override
	public void visit(EndSkipIPlusPlus endForSkip) {
		skipIPlusPlus = false;
	}
	// ================================== Statement_DoWhile ==================================
	private Stack<Integer> beginOfDoWhile = new Stack<Integer>();
	@Override
	public void visit(DoWhileBegin doWhileBegin) {
		currRecLevelBreak++;
		currRecLevelContinue++;
		beginOfDoWhile.push(Code.pc);
	}	
	
	@Override
	public void visit(DoWhileCondBegin doWhileCondBegin) {
		fixupContinue(); // ispita uslov
	}
	
	@Override
	public void visit(DoWhileCondEnd doWhileCondEnd) {
		// true
		
		Code.putJump(beginOfDoWhile.pop()); // na pocetak petlje
		
		// false
		Code.fixup(gotoElse.pop());
		fixupBreaks();
		
		currRecLevelBreak--;
		currRecLevelContinue--;
		
	}
	// ================================== Statement_ForEach ==================================
	private Obj foreachDesigObj = null;
	private Stack<Integer> forEachFixup = new Stack<Integer>();
	private Stack<Integer> forEachBegin= new Stack<Integer>();
	private int popCountBeforeReturn = 0;
	@Override
	public void visit(ForEachDesig forEachDesig) {
		popCountBeforeReturn++;
		currRecLevelContinue++;
		currRecLevelBreak++;
		foreachDesigObj = forEachDesig.getDesignator().node.obj;
		Code.loadConst(-1); // brojac
		
		// loop:
		forEachBegin.push(Code.pc);
		// exprStack -> i
		Code.loadConst(1);
		Code.put(Code.add);
		// exprStack -> i to je (i+1)
		Code.put(Code.dup);// exprStack -> i, i
	}
	@Override
	public void visit(ForEachDesigArr forEachDesigArr) {
		Code.load(forEachDesigArr.getDesignator().node.obj);
		// exprStack -> i, i, adr
		
		Code.put(Code.arraylength); // exprStack -> i, len
		forEachFixup.push(Code.pc+1);
		Code.putFalseJump(Code.lt, 0); // ako false, jump van petlje (na pop)
		// true
		// exprStack ->i
		Code.put(Code.dup); // exprStack ->i, i
		Code.load(forEachDesigArr.getDesignator().node.obj); // exprStack ->i, i, adr
		Code.put(Code.dup_x1); // exprStack ->i, adr, i, adr
		Code.put(Code.pop); // exprStack ->i, adr, i
		Code.put(Code.aload); // exprStack ->i, val
		Code.store(foreachDesigObj); // exprStack ->i
	}
	
	@Override
	public void visit(ForEachEnd forEachEnd) {
		fixupContinue();
		Code.putJump(forEachBegin.pop()); 
		// end for
		Code.fixup(forEachFixup.pop());
		fixupBreaks();
		Code.put(Code.pop);
		
		popCountBeforeReturn--;
		currRecLevelContinue--;
		currRecLevelBreak--;
	}
	
	// ================================== Statement_Switch ================================== 
	private Stack<Integer> gotoNextCase = new Stack<Integer>();
	private HashMap<Integer, Stack<Integer>>  gotoNextCaseBody = new HashMap<Integer, Stack<Integer>>();
	private Stack<Boolean>  swHasDefault = new  Stack<Boolean>();
	private Stack<Integer>  swDefault = new  Stack<Integer>();
	
	private int currSwitchRecLevel = 0;
	@Override
	public void visit(SwitchBeginAndExpr switchBegin) {
		currRecLevelBreak++;
		currSwitchRecLevel++;
		swHasDefault.push(false);
	}
	
	private void fixupNextCaseBody() {
		if(gotoNextCaseBody.containsKey(currSwitchRecLevel) &&
				!gotoNextCaseBody.get(currSwitchRecLevel).empty())
			Code.fixup(gotoNextCaseBody.get(currSwitchRecLevel).pop());
	}

	@Override
	public void visit(CaseBegin caseBegin) {
		// provera uslova
		Code.put(Code.dup);
		Code.loadConst(caseBegin.getVal());
		gotoNextCase.push(Code.pc+1);
		Code.putFalseJump(Code.eq, 0); 
		// uslov ispunjen
		Code.put(Code.pop); // necemo porediti vise
		
		// TELO 
		fixupNextCaseBody();
	}
	
	@Override
	public void visit(CaseBeginDefault CaseBeginDefault) {
		// provera uslova
		gotoNextCase.push(Code.pc+1);
		Code.putJump(0);
		
		// uslov ispunjen - nikad nece biti ispunjen
		// uvek cemo preskakati default osim ako ne propadnemo
		swHasDefault.pop();
		swHasDefault.push(true);
		
		swDefault.push(Code.pc);
		// ili sam propao ovde ili nije nista ispunjeno
		// ako sam propao onda pop ne treba
		// ako nista nije ispunjeno onda se pop vec desio
		
		
		// TELO 
		fixupNextCaseBody();
	}
	
	private int jumpOverDefaultPop = -1;
	@Override
	public void visit(Case caseEnd) {

		if(!(caseEnd.getParent().getParent() instanceof CasesEnd)) {
			// propadamo iz case, na TELO sledeceg
			if(!gotoNextCaseBody.containsKey(currSwitchRecLevel))
				gotoNextCaseBody.put(currSwitchRecLevel, new Stack<Integer>());
			
			gotoNextCaseBody.get(currSwitchRecLevel).push(Code.pc+1);
			Code.putJump(0);
			
		}else {
			// propadamo iz poslednjeg case, ali preskacemo default: jer je pop bio
			jumpOverDefaultPop = Code.pc+1;
			Code.putJump(0);
		}

		
		Code.fixup(gotoNextCase.pop()); // ovde se dodje da se izracuna sledeci case
	}
	
	
	@Override
	public void visit(Statement_Switch switchEnd) {
	
		// default: TELO - ovde se skace ako nije ispunjeno nista
		
		fixupNextCaseBody();	
		Code.put(Code.pop); // pop visak		
		if(swHasDefault.pop()) {
			Code.putJump(swDefault.pop());
			
		}
		
		
		// ovde cemo propasti ako propadamo (iz poslednjeg case)
		if(jumpOverDefaultPop >= 0) {
			Code.fixup(jumpOverDefaultPop);
			jumpOverDefaultPop = -1;
		}
		
		// break => u telu case => desio se pop => samo izadji iz switch
		fixupBreaks();
		
		if(gotoNextCaseBody.containsKey(currSwitchRecLevel)) 
			gotoNextCaseBody.remove(currSwitchRecLevel);
		currRecLevelBreak--;
		currSwitchRecLevel--;

	}
	// ================================== DesignatorStatement ================================== 
	
	// ================================== DesignatorStmt_Assign ================================== 
	@Override
	public void visit(DesignatorStmt_Assign dsAssign) {
		if(skipIPlusPlus) {
			skippedIs.push(dsAssign);
			return;
		}
		Code.store(dsAssign.getDesignator().node.obj);
	}
	
	// ================================== DesignatorStmt_Inc ================================== 
	@Override
	public void visit(DesignatorStmt_Inc dsInc) {
		if(skipIPlusPlus) {
			skippedIs.push(dsInc);
			return;
		}
		
		if(dsInc.getDesignator().node.obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(dsInc.getDesignator().node.obj);
		Code.loadConst(1);
		Code.put(Code.add);
		Code.store(dsInc.getDesignator().node.obj);
	}
	// ================================== DesignatorStmt_Dec ================================== 
	@Override
	public void visit(DesignatorStmt_Dec dsDec) {
		if(skipIPlusPlus) {
			skippedIs.push(dsDec);
			return;
		}
		if(dsDec.getDesignator().node.obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(dsDec.getDesignator().node.obj);
		Code.loadConst(1);
		Code.put(Code.sub);
		Code.store(dsDec.getDesignator().node.obj);
	}
	// ================================== DesignatorStmt_Call ================================== 
	@Override
	public void visit(DesignatorStmt_Call dsCall) {
		if(skipIPlusPlus) {
			skippedIs.push(dsCall);
			return;
		}
		// argumente stavimo na exprStack
		int s =  dsCall.getDesignator().node.obj.getAdr() - Code.pc;
		Code.put(Code.call);	Code.put2(s);
		if(!dsCall.getDesignator().node.obj.getType().equals(Tab.noType))
			Code.put(Code.pop);
	}
	// ================================== Expr ==================================
	
	// ================================== Expr_Ternary ==================================
	private Stack<Integer> gotoEndOfElse = new Stack<Integer>();
	@Override
	public void visit(TernaryFirstExpr endOfFirst) {
		// iz then grane
		gotoEndOfElse.push(Code.pc+1); // preko second
		Code.putJump(0);
		// iz condition == false
		Code.fixup(gotoElse.pop()); // na second
	}
	
	@Override
	public void visit(TernarySecondExpr endOfSecond) {
		Code.fixup(gotoEndOfElse.pop());
	}

	
	private Stack<Integer> gotoNextOr = new Stack<Integer>();
	private Stack<Integer> gotoEndOfCond = new Stack<Integer>();
	private Stack<Integer> gotoElse = new Stack<Integer>();
	
	
	// ================================== If-Else ==================================
	@Override
	public void visit(ElseBegin elseBegin) {
		gotoEndOfElse.push(Code.pc+1);
		Code.putJump(0); // over else
		Code.fixup(gotoElse.pop());
	}
	
	@Override
	public void visit(OptionalElse_Exist elseEnd) {
		Code.fixup(gotoEndOfElse.pop()); // over else
	}
	
	@Override
	public void visit(OptionalElse_E noElse) {
		Code.fixup(gotoElse.pop());
	}
	
	// ================================== Condition ==================================
	@Override
	public void visit(Condition endOfOrs) {
		gotoElse.push(Code.pc+1);
		Code.putJump(0); // else
		// fixup to then
		while(!gotoEndOfCond.empty())
			Code.fixup(gotoEndOfCond.pop());
	}
	
	@Override
	public void visit(CondTerm endOfAnds) {
		gotoEndOfCond.push(Code.pc+1);
		Code.putJump(0); // then
		// fixup when one is false to jump to next or
		while(!gotoNextOr.empty())
			Code.fixup(gotoNextOr.pop());
	}
	
	// Calculate CF and check if it's true or not
	// if one is false => gotoNextOr
	// if N are true => calculate N+1 and check
	@Override
	public void visit(CondFact_Relop condFactRelop) {
		// ( CF1 relop CF2 ) CF1 relop CF2 == false?
		gotoNextOr.push(Code.pc+1); // Yes
		Code.putFalseJump(getRelop(condFactRelop.getRelop()), 0); 
		// No
	}
	
	@Override
	public void visit(CondFact_Term condFactSingle) {
		// ( CF ) CF == false?
		Code.loadConst(0);
		gotoNextOr.push(Code.pc+1);	// Yes
		Code.putFalseJump(Code.ne, 0); 
		// No
	}
	
	private static int getRelop(Relop relop) {
		if(relop instanceof Relop_Eq)
			return Code.eq;
		else if(relop instanceof Relop_Ne)
			return Code.ne;
		else if(relop instanceof Relop_Gt)
			return Code.gt;
		else if(relop instanceof Relop_Ge)
			return Code.ge;
		else if(relop instanceof Relop_Lt)
			return Code.lt;
		else if(relop instanceof Relop_Le)
			return Code.le;
		else {
			System.err.println("Nevalidan relop [getRelop]");
			return -1;
		}
			
	}
	
	
	// ================================== Factor ================================== 
	@Override
	public void visit(Factor fact) {
		if(fact.getUnaryMinus() instanceof UnaryMinus_Exist) 
			Code.put(Code.neg);
	}
	// ================================== AddopTerms ================================== 
	@Override 
	public void visit(AddopTermsList term) {
		// val1, val2 na exprStack
		if(term.getAddop() instanceof Addop_Plus) 
			Code.put(Code.add);
		else if (term.getAddop() instanceof Addop_Minus) 
			Code.put(Code.sub);
		else 
			System.err.println("Greska [AddopTermsList]");
	}
	
	// ================================== MulopFactors ==================================
	@Override 
	public void visit(MulopFactorsList fact) {
		// val1, val2 na exprStack
		if(fact.getMulop() instanceof Mulop_Div) 
			Code.put(Code.div);
		else if (fact.getMulop() instanceof Mulop_Mod) 
			Code.put(Code.rem);
		else if(fact.getMulop() instanceof Mulop_Mul)
			Code.put(Code.mul);
		else 
			System.err.println("Greska [MulopFactorsList]");
	}
	
	// ================================== Factor ==================================
	
	public void visit(Factors_ArrayMax fact) { 
		

		Code.loadConst(-1); // exprStack -> max max
		Code.loadConst(-1); 
		// get array len
		Code.load(fact.node.obj); 
		Code.put(Code.arraylength); 
		// exprStack -> max max, i
		
		// loop:
		int loop = Code.pc;
		Code.put(Code.dup);
		Code.loadConst(0); 
		// max max i i 0
		int fixupBreak = Code.pc + 1;
		Code.putFalseJump(Code.ne, 0); // jeq break
		// max max i
		Code.loadConst(1);
		Code.put(Code.sub);
		// max max ,  i (i-1)
		Code.put(Code.dup); // max max , i, i 
		Code.load(fact.node.obj); // maxmax , i, i, addr
		Code.put(Code.dup_x1);
		Code.put(Code.pop); // max max , i, addr, i 
		Code.put(Code.aload); // max max, i, arr[i]
		Code.put(Code.dup_x1);// max max,  arr[i], i,  arr[i]
		Code.put(Code.pop); // max max,  arr[i], i
		Code.put(Code.dup_x2);
		Code.put(Code.pop); // max, i, max,  arr[i] 
		Code.put(Code.dup_x1);// max, i, arr[i], max, arr[i]  
		
		int fixupMax = Code.pc + 1;
		Code.putFalseJump(Code.lt, 0); // jge pop <=> nije nov max
		// max < arr[i]
		// max, i, arr[i] -> hocemo arr[i], i jer je arr[i] nov max
		Code.put(Code.dup_x2);//arr[i], max, i, arr[i]
		Code.put(Code.pop);//arr[i], max, i
		Code.put(Code.dup_x1);//arr[i],i, max,i
		Code.put(Code.pop);
		Code.put(Code.pop);
		int duplicateFixup = Code.pc+1;
		Code.putJump(0); // na duplicate
		// pop:
		Code.fixup(fixupMax);// max, i, arr[i]
		Code.put(Code.pop); 
		
		Code.fixup(duplicateFixup);
		// duplicate:
		// max, i  -> treba nam max, max, i da bismo otisli na pocetak petlje
		Code.put(Code.dup_x1); //  i, max, i 
		Code.put(Code.pop);  //  i, max
		Code.put(Code.dup);//  i, max, max
		Code.put(Code.dup_x2);// max i, max, max
		Code.put(Code.pop); // max i, max
		Code.put(Code.dup_x2);// max max i, max
		Code.put(Code.pop);// max max i
		
		// goto loop
		Code.putJump(loop);
		// break:
		// na exprStack je max ili -1 ako je arraylen 0
		// max max i
		Code.fixup(fixupBreak);
		Code.put(Code.pop);
		Code.put(Code.pop);
		// max
	}
	
	@Override
	public void visit(Factors_Num fact) {
		Code.loadConst(fact.getN1());
	}
	
	@Override
	public void visit(Factors_Char fact) {
		Code.loadConst(fact.getC1());
	}
	
	@Override
	public void visit(Factors_Bool fact) {
		Code.loadConst(fact.getB1());
	}
	
	@Override
	public void visit(Factors_Designator fact) {
		// ako je arr.length onda to nije u compile time vec runtime, pa se nece ucitavati ovde
		// vec ce arraylength instrukcija postaviti na stek
		if(fact.getDesignator().node.arrayLenObj == null) 
			Code.load(fact.getDesignator().node.obj);
	}
	
	// nizovi
	@Override
	public void visit(Factors_NewArray newArray) {
		byte b;
		if(newArray.node.struct.getElemType().equals(Tab.charType))
			b = 0;
		else 
			b = 1;
		// duzina niza na exprStack
		Code.put(Code.newarray);	Code.put(b);
	}
	
	@Override
	public void visit(Factors_Call factCall) {
		// argumente stavimo na exprStack
		int s =  factCall.getDesignator().node.obj.getAdr() - Code.pc;
		Code.put(Code.call);	Code.put2(s);
//		Code.put(Code.pop); // ne treba jer kad je faktor onda se koristi povratna vrednost
	}
	
	// ================================== Designator ================================== 					
	@Override
	public void visit(DesignatorArrayName arrayAdr) {
		
		Code.load(arrayAdr.node.obj); // stavim adr niza na exprStack
	}
	
	@Override
	public void visit(Designator_Length arrayLen) {
		Code.load(arrayLen.node.arrayLenObj);
		Code.put(Code.arraylength);
	}
}
