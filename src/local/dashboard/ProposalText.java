package local.dashboard;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where a fee proposal begins, taken from AORMS-Mobile (MIT, Holagundi Works), which adapted it from the Council of Architecture's conditions of engagement.
 * A draft to be changed, not a form of the Council. What stands in [brackets] has to be filled in before it goes out.
 */
final class ProposalText {
    static final String[] SERVICES={"Architecture","Interiors","Landscape","Something else"};
    private static final String[] SCOPE={
        "Brief and site appraisal; concept and developed design; drawings for the approvals that apply; construction documents and specifications; tender advice; periodic review of construction; help at completion and record drawings.",
        "Space planning, interior concepts, finishes, furniture and lighting; coordination of the engineering services assigned; approval and working drawings; specifications, tender advice, review of samples and shop drawings; periodic review on site.",
        "Site appraisal, grading, drainage, irrigation, hardscape and planting; landscape structures, furniture and lighting; coordination of external services; approval and working drawings, specifications, tender advice; periodic review on site."};
    private static final String WITHOUT="Only the services named here are included. Resident supervision, specialist appointments, procurement, execution and work outside this scope need an agreement of their own.";
    private static final String TERMS="1. The client gives the brief, ownership records, surveys and investigations, approves each stage promptly and pays the authorities’ charges.\n"
        +"2. The architect performs the agreed services with reasonable care. Periodic visits do not replace day-to-day supervision appointed by the client, or the contractor’s responsibility for execution and safety.\n"
        +"3. Additional scope, revisions, fees and their effect on time are agreed in writing before going ahead.\n"
        +"4. The stages are cumulative parts of the fee, not additional charges. Earlier payments and any advance are taken into account in each invoice.\n"
        +"5. Advance, documentation charges and reimbursable expenses: [amounts and how they are adjusted].\n"
        +"6. Programme and site visits: [dates of the deliverables, time for the client’s replies and number of visits].\n"
        +"7. The design stays the property of the architect. Its use for this project is permitted; any reuse needs agreed terms.\n"
        +"8. Either party may end this agreement for a substantial default of the other with at least 30 days’ written notice. Fees earned are settled and the handover is agreed.\n"
        +"9. Disputes are first resolved in writing, then by arbitration under Indian law, at [place].";
    private static final String[][] STAGES={{"Concept","10"},{"Developed scheme","20"},{"Approval submission","30"},{"Approval stage","35"},{"Detailed documents","45"},{"Tender advice","55"},{"Documents to start construction","65"},{"Work 20% complete","70"},{"Work 40% complete","75"},{"Work 60% complete","80"},{"Work 80% complete","85"},{"Virtual completion","90"},{"Completion records","100"}};
    private ProposalText() { }

    /** Puts the words and stages for one of the services into a new proposal. */
    static void fill(Record made,int service) {
        made.set("basis",Record.Fees.LUMP); if(service>=SCOPE.length) { stage(made,"Completion","100"); return; }
        made.set("scope",SCOPE[service]); made.set("without",WITHOUT); made.set("terms",TERMS); for(int i=0;i<STAGES.length;i++) if(service==0 || i!=2) stage(made,STAGES[i][0],STAGES[i][1]);
    }
    private static void stage(Record made,String name,String percent) { Map<String,String> one=new LinkedHashMap<>(); one.put("name",name); one.put("percent",percent); made.lines.add(one); }
}
