package edu.csu.campusloop.service;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;

public interface SwapService {
    Result<List<SwapCandidate>> candidates(SwapCandidateQuery q);

    Result<SwapView> match(SwapCandidateQuery q);

    Result<SwapView> detail(SwapArriveDto q);

    Result<SwapView> confirm(SwapConfirmDto q);

    Result<SwapView> cancel(SwapCancelDto q);

    Result<SwapView> appoint(SwapAppointDto q);

    Result<SwapView> arrive(SwapArriveDto q);

    Result<SwapView> verify(SwapVerifyDto q);
}
