package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.vo.CreditLogView;
import edu.csu.campusloop.vo.ProfileView;

public interface ProfileService {
    Result<ProfileView> profile();

    Result<Page<CreditLogView>> credit(PageQuery query);
}
